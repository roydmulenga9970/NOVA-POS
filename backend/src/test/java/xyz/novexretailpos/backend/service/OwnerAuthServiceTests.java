package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.OwnerAuthResponse;
import xyz.novexretailpos.backend.dto.OwnerLoginRequest;
import xyz.novexretailpos.backend.entity.Owner;
import xyz.novexretailpos.backend.repository.OwnerRepository;
import xyz.novexretailpos.backend.security.JwtTokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnerAuthServiceTests {

    @Mock OwnerRepository ownerRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtTokenService jwtTokenService;

    private OwnerAuthService service;
    private Owner owner;

    private static final String EMAIL = "owner@example.com";
    private static final String PASSWORD = "StrongPassword123!";
    private static final String PASSWORD_HASH = "bcrypt-password-hash";

    @BeforeEach
    void setUp() {
        service = new OwnerAuthService(
                ownerRepository,
                passwordEncoder,
                jwtTokenService
        );

        owner = new Owner("Manager", PASSWORD_HASH);
        owner.activate(EMAIL, PASSWORD_HASH);
    }

    @Test
    void successfulLoginIssuesOwnerToken() {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(900);

        when(ownerRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(owner));
        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH))
                .thenReturn(true);
        when(jwtTokenService.issueOwnerToken(
                owner.getId(), owner.getName(), owner.getTokenVersion()
        )).thenReturn(new JwtTokenService.IssuedToken(
                "owner.jwt.token", issuedAt, expiresAt, 900
        ));

        OwnerAuthResponse response = service.login(
                new OwnerLoginRequest(" OWNER@EXAMPLE.COM ", PASSWORD)
        );

        assertEquals("owner.jwt.token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals("OWNER", response.role());
        assertEquals(owner.getId(), response.ownerId());
        assertEquals("Manager", response.name());
        assertEquals(900, response.expiresIn());

        verify(jwtTokenService).issueOwnerToken(
                owner.getId(), owner.getName(), owner.getTokenVersion()
        );
    }

    @Test
    void incorrectPasswordIsRejectedWithoutIssuingToken() {
        when(ownerRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(owner));
        when(passwordEncoder.matches("WrongPassword123!", PASSWORD_HASH))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new OwnerLoginRequest(
                        EMAIL, "WrongPassword123!"
                ))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(jwtTokenService, never()).issueOwnerToken(
                any(), anyString(), anyInt()
        );
    }

    @Test
    void unknownEmailIsRejected() {
        when(ownerRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new OwnerLoginRequest(EMAIL, PASSWORD))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtTokenService, never()).issueOwnerToken(
                any(), anyString(), anyInt()
        );
    }

    @Test
    void inactiveOwnerIsRejected() {
        owner.setActive(false);

        when(ownerRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(owner));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new OwnerLoginRequest(EMAIL, PASSWORD))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtTokenService, never()).issueOwnerToken(
                any(), anyString(), anyInt()
        );
    }

    @Test
    void passwordLongerThanBcryptLimitIsRejected() {
        String longPassword = "A".repeat(73);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new OwnerLoginRequest(EMAIL, longPassword))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(ownerRepository, never()).findByEmailIgnoreCase(anyString());
        verify(jwtTokenService, never()).issueOwnerToken(
                any(), anyString(), anyInt()
        );
    }
}
