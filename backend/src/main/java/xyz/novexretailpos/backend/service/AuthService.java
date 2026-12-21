package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.AdminLoginRequest;
import xyz.novexretailpos.backend.dto.AuthResponse;
import xyz.novexretailpos.backend.dto.CashierLoginRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.repository.EmployeeRepository;
import xyz.novexretailpos.backend.security.JwtTokenService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MINUTES = 15;

    private final BusinessRepository businessRepository;
    private final BusinessEmployeeRepository businessEmployeeRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthService(
            BusinessRepository businessRepository,
            BusinessEmployeeRepository businessEmployeeRepository,
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService
    ) {
        this.businessRepository = businessRepository;
        this.businessEmployeeRepository = businessEmployeeRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse adminLogin(AdminLoginRequest request) {
        Business business = requireActiveBusiness(request.businessId());

        BusinessEmployee membership = businessEmployeeRepository
                .findFirstByBusinessIdAndRoleAndActiveTrue(
                        business.getId(),
                        EmployeeRole.ADMIN
                )
                .orElseThrow(this::invalidCredentials);

        return authenticate(
                business,
                membership,
                EmployeeRole.ADMIN,
                request.pin()
        );
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse cashierLogin(CashierLoginRequest request) {
        Business business = requireActiveBusiness(request.businessId());

        BusinessEmployee membership = businessEmployeeRepository
                .findByBusinessIdAndLoginNameIgnoreCaseAndActiveTrue(
                        business.getId(),
                        request.name().trim()
                )
                .filter(item -> item.getRole() == EmployeeRole.CASHIER)
                .orElseThrow(this::invalidCredentials);

        return authenticate(
                business,
                membership,
                EmployeeRole.CASHIER,
                request.pin()
        );
    }

    private Business requireActiveBusiness(Long businessId) {
        Business business = businessRepository.findById(businessId)
                .filter(Business::isActive)
                .orElseThrow(this::invalidCredentials);

        if (business.getOwner() == null || !business.getOwner().isActive()) {
            throw invalidCredentials();
        }

        return business;
    }

    private AuthResponse authenticate(
            Business business,
            BusinessEmployee membership,
            EmployeeRole expectedRole,
            String pin
    ) {
        Employee employee = employeeRepository
                .findById(membership.getEmployee().getId())
                .filter(Employee::isActive)
                .filter(item -> item.getRole() == expectedRole)
                .orElseThrow(this::invalidCredentials);

        if (!membership.isActive() || membership.getRole() != expectedRole) {
            throw invalidCredentials();
        }

        Instant now = Instant.now();

        if (employee.getLockedUntil() != null) {
            if (now.isBefore(employee.getLockedUntil())) {
                throw invalidCredentials();
            }

            employee.resetFailedLoginAttempts();
        }

        if (pin.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(pin, employee.getPinHash())) {

            employee.incrementFailedLoginAttempts();

            if (employee.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                employee.setLockedUntil(
                        now.plusSeconds(LOCKOUT_MINUTES * 60)
                );
            }

            throw invalidCredentials();
        }

        employee.resetFailedLoginAttempts();

        JwtTokenService.IssuedToken issued =
                jwtTokenService.issueEmployeeToken(
                        employee.getId(),
                        membership.getLoginName(),
                        expectedRole.name(),
                        employee.getTokenVersion(),
                        business.getId()
                );

        return new AuthResponse(
                issued.accessToken(),
                "Bearer",
                issued.expiresIn(),
                employee.getId(),
                membership.getLoginName(),
                expectedRole.name(),
                issued.issuedAt(),
                issued.expiresAt()
        );
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid business, name or PIN"
        );
    }
}
