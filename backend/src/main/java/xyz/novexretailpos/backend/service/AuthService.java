package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.AdminLoginRequest;
import xyz.novexretailpos.backend.dto.AuthResponse;
import xyz.novexretailpos.backend.dto.CashierLoginRequest;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.repository.EmployeeRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MINUTES = 15;

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long expirationMs;

    public AuthService(
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            @Value("${app.jwt.expiration-ms}") long expirationMs
    ) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.expirationMs = expirationMs;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse adminLogin(AdminLoginRequest request) {
        Employee admin = employeeRepository
                .findFirstByRoleAndActiveTrue(EmployeeRole.ADMIN)
                .orElseThrow(this::invalidCredentials);

        return authenticate(admin, request.pin());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse cashierLogin(CashierLoginRequest request) {
        Employee cashier = employeeRepository
                .findByNameIgnoreCaseAndActiveTrue(request.name().trim())
                .filter(employee -> employee.getRole() == EmployeeRole.CASHIER)
                .orElseThrow(this::invalidCredentials);

        return authenticate(cashier, request.pin());
    }

    private AuthResponse authenticate(Employee employee, String pin) {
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
                employee.setLockedUntil(now.plusSeconds(LOCKOUT_MINUTES * 60));
            }

            throw invalidCredentials();
        }

        employee.resetFailedLoginAttempts();

        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusMillis(expirationMs);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("novexretailpos-backend")
                .subject(employee.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("name", employee.getName())
                .claim("roles", List.of(employee.getRole().name()))
                .claim("tokenVersion", employee.getTokenVersion())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();

        return new AuthResponse(
                token,
                "Bearer",
                expirationMs / 1000,
                employee.getId(),
                employee.getName(),
                employee.getRole().name(),
                issuedAt,
                expiresAt
        );
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid name or PIN"
        );
    }
}
