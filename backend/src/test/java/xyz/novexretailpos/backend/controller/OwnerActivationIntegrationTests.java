package xyz.novexretailpos.backend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@AutoConfigureMockMvc
class OwnerActivationIntegrationTests {

    private static final String TEST_PIN = "482619";
    private static final String WRONG_PIN = "000000";

    private static final String TEST_PIN_HASH =
            "$2b$12$JqoQWjnKV70.yTvg6HoeoO1uS2BGZxGSbxe3vxDBPzsGecfR7UlA6";

    private static final String TEST_PASSWORD = "StrongTestPass!2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /*
     * Every test starts with the same isolated PostgreSQL fixture.
     * application.properties points exclusively to novex_pos_test.
     */
    @BeforeEach
    void resetTestFixture() {

        assertEquals(1, jdbc.update("""
                UPDATE owners
                SET email = NULL,
                    password_hash = '!pending-activation!',
                    active = FALSE,
                    token_version = 0,
                    activated_at = NULL,
                    updated_at = NOW()
                WHERE id = 1
                """));

        assertEquals(1, jdbc.update("""
                UPDATE employees
                SET pin_hash = ?,
                    active = TRUE,
                    role = 'ADMIN',
                    failed_login_attempts = 0,
                    locked_until = NULL,
                    updated_at = NOW()
                WHERE id = 1
                """, TEST_PIN_HASH));

        assertEquals(1, jdbc.update("""
                UPDATE business_employees
                SET login_name = 'Manager',
                    role = 'ADMIN',
                    active = TRUE
                WHERE business_id = 1
                  AND employee_id = 1
                """));
    }

    @Test
    void successfulActivationNormalizesEmailAndPersistsOwner()
            throws Exception {

        activate(TEST_PIN, "  OWNER@EXAMPLE.COM  ", TEST_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(1))
                .andExpect(jsonPath("$.name").value("Manager"))
                .andExpect(jsonPath("$.email").value("owner@example.com"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.activatedAt").isNotEmpty());

        String storedEmail = jdbc.queryForObject(
                "SELECT email FROM owners WHERE id = 1",
                String.class
        );

        String storedPasswordHash = jdbc.queryForObject(
                "SELECT password_hash FROM owners WHERE id = 1",
                String.class
        );

        String storedManagerPinHash = jdbc.queryForObject(
                "SELECT pin_hash FROM employees WHERE id = 1",
                String.class
        );

        assertEquals("owner@example.com", storedEmail);
        assertTrue(passwordEncoder.matches(TEST_PASSWORD, storedPasswordHash));
        assertNotEquals(TEST_PASSWORD, storedPasswordHash);

        // Owner activation must never replace the employee's PIN.
        assertEquals(TEST_PIN_HASH, storedManagerPinHash);

        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));

        assertEquals(0, jdbc.queryForObject(
                "SELECT failed_login_attempts FROM employees WHERE id = 1",
                Integer.class
        ));
    }

    @Test
    void incorrectPinReturnsUnauthorizedAndPersistsFailedAttempt()
            throws Exception {

        activate(WRONG_PIN, "owner@example.com", TEST_PASSWORD)
                .andExpect(status().isUnauthorized());

        assertEquals(1, jdbc.queryForObject(
                "SELECT failed_login_attempts FROM employees WHERE id = 1",
                Integer.class
        ));

        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));
    }

    @Test
    void fifthIncorrectPinLocksManagerForFifteenMinutes()
            throws Exception {

        for (int attempt = 1; attempt <= 5; attempt++) {
            activate(WRONG_PIN, "owner@example.com", TEST_PASSWORD)
                    .andExpect(status().isUnauthorized());
        }

        assertEquals(5, jdbc.queryForObject(
                "SELECT failed_login_attempts FROM employees WHERE id = 1",
                Integer.class
        ));

        assertEquals(Boolean.TRUE, jdbc.queryForObject("""
                SELECT locked_until > NOW()
                FROM employees
                WHERE id = 1
                """, Boolean.class));

        // Even the correct PIN must be rejected while the account is locked.
        activate(TEST_PIN, "owner@example.com", TEST_PASSWORD)
                .andExpect(status().isLocked());

        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));
    }

    @Test
    void repeatedActivationCannotChangeExistingOwnerCredentials()
            throws Exception {

        activate(TEST_PIN, "owner@example.com", TEST_PASSWORD)
                .andExpect(status().isOk());

        activate(TEST_PIN, "attacker@example.com",
                "AnotherStrongPass!2026")
                .andExpect(status().isConflict());

        assertEquals("owner@example.com", jdbc.queryForObject(
                "SELECT email FROM owners WHERE id = 1",
                String.class
        ));

        String storedHash = jdbc.queryForObject(
                "SELECT password_hash FROM owners WHERE id = 1",
                String.class
        );

        assertTrue(passwordEncoder.matches(TEST_PASSWORD, storedHash));
    }

    @Test
    void invalidEmailIsRejectedBeforePinVerification()
            throws Exception {

        activate(TEST_PIN, "not-an-email", TEST_PASSWORD)
                .andExpect(status().isBadRequest());

        assertEquals(0, jdbc.queryForObject(
                "SELECT failed_login_attempts FROM employees WHERE id = 1",
                Integer.class
        ));

        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));
    }

    @Test
    void weakPasswordIsRejectedWithoutChangingOwner()
            throws Exception {

        activate(TEST_PIN, "owner@example.com", "weakpassword")
                .andExpect(status().isBadRequest());

        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));

        assertEquals(0, jdbc.queryForObject(
                "SELECT failed_login_attempts FROM employees WHERE id = 1",
                Integer.class
        ));
    }
@Test
void concurrentActivationAllowsExactlyOneRequestToSucceed()
        throws Exception {

    String email = "concurrent-owner@example.com";
    String password = "ConcurrentStrongPass!2026";

    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(2);

    String requestBody = """
            {
                "managerPin": "%s",
                "email": "%s",
                "password": "%s"
            }
            """.formatted(TEST_PIN, email, password);

    try {
        java.util.concurrent.Callable<Integer> request = () -> {
            ready.countDown();

            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Request start timed out");
            }

            return mockMvc.perform(post("/api/auth/owner-activation")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Future<Integer> first = executor.submit(request);
        Future<Integer> second = executor.submit(request);

        assertTrue(ready.await(10, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(
                first.get(30, TimeUnit.SECONDS),
                second.get(30, TimeUnit.SECONDS)
        );

        assertEquals(1L, statuses.stream().filter(s -> s == 200).count());
        assertEquals(1L, statuses.stream().filter(s -> s == 409).count());

        assertEquals(email, jdbc.queryForObject(
                "SELECT email FROM owners WHERE id = 1",
                String.class
        ));

        String storedHash = jdbc.queryForObject(
                "SELECT password_hash FROM owners WHERE id = 1",
                String.class
        );

        assertTrue(passwordEncoder.matches(password, storedHash));

        assertEquals(TEST_PIN_HASH, jdbc.queryForObject(
                "SELECT pin_hash FROM employees WHERE id = 1",
                String.class
        ));

        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT active FROM owners WHERE id = 1",
                Boolean.class
        ));

    } finally {
        start.countDown();
        executor.shutdownNow();
    }
}
    private ResultActions activate(
            String pin,
            String email,
            String password
    ) throws Exception {

        String requestBody = """
                {
                    "managerPin": "%s",
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(pin, email, password);

        return mockMvc.perform(post("/api/auth/owner-activation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }
}
