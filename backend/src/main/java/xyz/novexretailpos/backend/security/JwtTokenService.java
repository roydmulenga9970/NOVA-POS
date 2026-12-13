package xyz.novexretailpos.backend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final long expirationMs;

    public JwtTokenService(
            JwtEncoder jwtEncoder,
            @Value("${app.jwt.expiration-ms}") long expirationMs
    ) {
        if (expirationMs <= 0) {
            throw new IllegalArgumentException(
                    "JWT expiration must be greater than zero"
            );
        }

        this.jwtEncoder = jwtEncoder;
        this.expirationMs = expirationMs;
    }

    public IssuedToken issueOwnerToken(
            Long ownerId,
            String ownerName,
            int tokenVersion
    ) {
        return issue(
                TokenType.OWNER,
                ownerId,
                ownerName,
                List.of("OWNER"),
                tokenVersion,
                null
        );
    }

    public IssuedToken issueEmployeeToken(
            Long employeeId,
            String employeeName,
            String role,
            int tokenVersion,
            Long businessId
    ) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Employee role is required");
        }

        return issue(
                TokenType.EMPLOYEE,
                employeeId,
                employeeName,
                List.of(role),
                tokenVersion,
                businessId
        );
    }

    private IssuedToken issue(
            TokenType type,
            Long subjectId,
            String name,
            List<String> roles,
            int tokenVersion,
            Long businessId
    ) {
        if (subjectId == null || subjectId <= 0) {
            throw new IllegalArgumentException(
                    "JWT subject ID must be positive"
            );
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("JWT name is required");
        }

        if (tokenVersion < 0) {
            throw new IllegalArgumentException(
                    "JWT token version cannot be negative"
            );
        }

        if (type == TokenType.EMPLOYEE
                && (businessId == null || businessId <= 0)) {
            throw new IllegalArgumentException(
                    "Employee tokens require a positive business ID"
            );
        }

        if (type == TokenType.OWNER && businessId != null) {
            throw new IllegalArgumentException(
                    "Owner tokens cannot contain a business ID"
            );
        }

        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusMillis(expirationMs);

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(JwtClaimNames.ISSUER)
                .subject(subjectId.toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(JwtClaimNames.TYPE, type.name())
                .claim(JwtClaimNames.NAME, name.trim())
                .claim(JwtClaimNames.ROLES, List.copyOf(roles))
                .claim(JwtClaimNames.TOKEN_VERSION, tokenVersion);

        if (businessId != null) {
            claims.claim(JwtClaimNames.BUSINESS_ID, businessId);
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims.build())
        ).getTokenValue();

        return new IssuedToken(
                token,
                issuedAt,
                expiresAt,
                expirationMs / 1000
        );
    }

    public record IssuedToken(
            String accessToken,
            Instant issuedAt,
            Instant expiresAt,
            long expiresIn
    ) {
    }
}
