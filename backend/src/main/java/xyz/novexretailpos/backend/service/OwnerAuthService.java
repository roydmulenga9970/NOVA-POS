package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.OwnerAuthResponse;
import xyz.novexretailpos.backend.dto.OwnerLoginRequest;
import xyz.novexretailpos.backend.entity.Owner;
import xyz.novexretailpos.backend.repository.OwnerRepository;
import xyz.novexretailpos.backend.security.JwtTokenService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class OwnerAuthService {

    private final OwnerRepository ownerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public OwnerAuthService(
            OwnerRepository ownerRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService
    ) {
        this.ownerRepository = ownerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional(readOnly = true)
    public OwnerAuthResponse login(OwnerLoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String password = request.password();

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }

        Owner owner = ownerRepository.findByEmailIgnoreCase(email)
                .filter(Owner::isActive)
                .orElseThrow(this::invalidCredentials);

        if (!passwordEncoder.matches(password, owner.getPasswordHash())) {
            throw invalidCredentials();
        }

        JwtTokenService.IssuedToken issued =
                jwtTokenService.issueOwnerToken(
                        owner.getId(),
                        owner.getName(),
                        owner.getTokenVersion()
                );

        return new OwnerAuthResponse(
                issued.accessToken(),
                "Bearer",
                issued.expiresIn(),
                owner.getId(),
                owner.getName(),
                "OWNER",
                issued.issuedAt(),
                issued.expiresAt()
        );
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        );
    }
}
