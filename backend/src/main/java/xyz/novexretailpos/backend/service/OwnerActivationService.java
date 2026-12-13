package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.OwnerActivationRequest;
import xyz.novexretailpos.backend.dto.OwnerActivationResponse;
import xyz.novexretailpos.backend.entity.*;
import xyz.novexretailpos.backend.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

@Service
public class OwnerActivationService {

    private static final String PILOT_BUSINESS = "ELON'S ELECTRONICS";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;

    private final BusinessRepository businessRepository;
    private final BusinessEmployeeRepository businessEmployeeRepository;
    private final EmployeeRepository employeeRepository;
    private final OwnerRepository ownerRepository;
    private final PasswordEncoder passwordEncoder;

    public OwnerActivationService(
            BusinessRepository businessRepository,
            BusinessEmployeeRepository businessEmployeeRepository,
            EmployeeRepository employeeRepository,
            OwnerRepository ownerRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.businessRepository = businessRepository;
        this.businessEmployeeRepository = businessEmployeeRepository;
        this.employeeRepository = employeeRepository;
        this.ownerRepository = ownerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public OwnerActivationResponse activate(OwnerActivationRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        validatePassword(request.password());
        validateBcryptInput(request.managerPin(), "Manager PIN");
        validateBcryptInput(request.password(), "Password");

        Business business = businessRepository
                .findFirstByNameIgnoreCaseAndActiveTrue(PILOT_BUSINESS)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pilot business is unavailable"));

        BusinessEmployee membership = businessEmployeeRepository
                .findFirstByBusinessIdAndRoleAndActiveTrue(
                        business.getId(), EmployeeRole.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Manager account is unavailable"));

        Employee membershipEmployee = membership.getEmployee();

        Employee employee = employeeRepository
                .findByIdAndActiveTrue(membershipEmployee.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Manager verification failed"));

        if (!membership.isActive()
                || membership.getRole() != EmployeeRole.ADMIN
                || employee.getRole() != EmployeeRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Manager verification failed");
        }

        Instant now = Instant.now();

        if (employee.getLockedUntil() != null) {
            if (employee.getLockedUntil().isAfter(now)) {
                throw new ResponseStatusException(
                        HttpStatus.LOCKED, "Manager account is temporarily locked");
            }
            employee.resetFailedLoginAttempts();
        }

        if (!passwordEncoder.matches(request.managerPin(), employee.getPinHash())) {
            employee.incrementFailedLoginAttempts();

            if (employee.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                employee.setLockedUntil(now.plusSeconds(LOCK_MINUTES * 60L));
            }

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Manager verification failed");
        }

        employee.resetFailedLoginAttempts();

        Long ownerId = business.getOwner().getId();

        Owner owner = ownerRepository.findByIdAndActiveFalse(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Owner account is already activated"));

        if (ownerRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email address is already in use");
        }

        String passwordHash = passwordEncoder.encode(request.password());

        owner.activate(email, passwordHash);
        ownerRepository.saveAndFlush(owner);

        return new OwnerActivationResponse(
                owner.getId(),
                owner.getName(),
                owner.getEmail(),
                owner.isActive(),
                owner.getActivatedAt()
        );
    }

    private void validatePassword(String password) {
        boolean valid = password.length() >= 12
                && password.matches(".*[A-Z].*")
                && password.matches(".*[a-z].*")
                && password.matches(".*[0-9].*")
                && password.matches(".*[^A-Za-z0-9].*");

        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 12 characters, including uppercase, lowercase, a number and a special character");
        }
    }

    private void validateBcryptInput(String value, String field) {
        if (value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, field + " exceeds the supported length");
        }
    }
}
