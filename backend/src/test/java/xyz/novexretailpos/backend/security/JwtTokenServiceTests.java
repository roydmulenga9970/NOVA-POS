package xyz.novexretailpos.backend.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JwtTokenServiceTests {

    private JwtEncoder jwtEncoder;
    private JwtTokenService service;
    private ArgumentCaptor<JwtEncoderParameters> parametersCaptor;

    @BeforeEach
    void setUp() {
        jwtEncoder = mock(JwtEncoder.class);
        service = new JwtTokenService(jwtEncoder, 900_000);
        parametersCaptor = ArgumentCaptor.forClass(JwtEncoderParameters.class);

        when(jwtEncoder.encode(any())).thenAnswer(invocation ->
                Jwt.withTokenValue("test-token")
                        .header("alg", "HS256")
                        .claim("sub", "1")
                        .build()
        );
    }

    @Test
    void issuesOwnerTokenWithoutBusinessContext() {
        JwtTokenService.IssuedToken issued =
                service.issueOwnerToken(7L, "Owner", 3);

        verify(jwtEncoder).encode(parametersCaptor.capture());
        Map<String, Object> claims =
                parametersCaptor.getValue().getClaims().getClaims();

        assertEquals("test-token", issued.accessToken());
        assertEquals("novexretailpos-backend", claims.get("iss"));
        assertEquals("7", claims.get("sub"));
        assertEquals("OWNER", claims.get("type"));
        assertEquals("Owner", claims.get("name"));
        assertEquals(List.of("OWNER"), claims.get("roles"));
        assertEquals(3, claims.get("tokenVersion"));
        assertFalse(claims.containsKey("businessId"));
        assertEquals(900L, issued.expiresIn());
        assertEquals(issued.issuedAt().plusMillis(900_000), issued.expiresAt());
    }

    @Test
    void issuesEmployeeTokenWithBusinessContext() {
        JwtTokenService.IssuedToken issued =
                service.issueEmployeeToken(12L, "Cashier", "CASHIER", 4, 9L);

        verify(jwtEncoder).encode(parametersCaptor.capture());
        Map<String, Object> claims =
                parametersCaptor.getValue().getClaims().getClaims();

        assertEquals("12", claims.get("sub"));
        assertEquals("EMPLOYEE", claims.get("type"));
        assertEquals("Cashier", claims.get("name"));
        assertEquals(List.of("CASHIER"), claims.get("roles"));
        assertEquals(4, claims.get("tokenVersion"));
        assertEquals(9L, claims.get("businessId"));
        assertNotNull(issued.issuedAt());
        assertNotNull(issued.expiresAt());
    }

    @Test
    void rejectsEmployeeTokenWithoutBusinessId() {
        assertThrows(IllegalArgumentException.class, () ->
                service.issueEmployeeToken(12L, "Cashier", "CASHIER", 0, null)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void rejectsOwnerTokenWithInvalidIdentity() {
        assertThrows(IllegalArgumentException.class, () ->
                service.issueOwnerToken(0L, "Owner", 0)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void rejectsNegativeTokenVersion() {
        assertThrows(IllegalArgumentException.class, () ->
                service.issueOwnerToken(7L, "Owner", -1)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void rejectsOwnerTokenWithBusinessIdThroughSharedIssuerInvariant() {
        assertThrows(IllegalArgumentException.class, () ->
                service.issueEmployeeToken(7L, "Owner", "OWNER", 0, null)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void rejectsZeroExpiration() {
        assertThrows(IllegalArgumentException.class, () ->
                new JwtTokenService(jwtEncoder, 0)
        );

        verifyNoInteractions(jwtEncoder);
    }
}
