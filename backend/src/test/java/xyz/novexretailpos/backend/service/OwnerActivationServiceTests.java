package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.OwnerActivationRequest;
import xyz.novexretailpos.backend.entity.*;
import xyz.novexretailpos.backend.repository.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnerActivationServiceTests {

    @Mock BusinessRepository businessRepository;
    @Mock BusinessEmployeeRepository membershipRepository;
    @Mock EmployeeRepository employeeRepository;
    @Mock OwnerRepository ownerRepository;
    @Mock PasswordEncoder passwordEncoder;

    private OwnerActivationService service;
    private Owner owner;
    private Employee manager;
    private Business business;
    private BusinessEmployee membership;

    private static final String PIN = "1234";
    private static final String PIN_HASH = "$2a$12$existingManagerPinHash";
    private static final String PASSWORD = "StrongPassword123!";

    @BeforeEach
    void setUp() {
        service = new OwnerActivationService(
                businessRepository,
                membershipRepository,
                employeeRepository,
                ownerRepository,
                passwordEncoder
        );

        owner = new Owner("Manager", "!pending-activation!");
        manager = new Employee("Manager", EmployeeRole.ADMIN, PIN_HASH);
        business = new Business("ELON'S ELECTRONICS", owner);
        membership = new BusinessEmployee(
                business, manager, "Manager", EmployeeRole.ADMIN
        );

        lenient().when(businessRepository.findFirstByNameIgnoreCaseAndActiveTrue(
                "ELON'S ELECTRONICS")).thenReturn(Optional.of(business));

        lenient().when(membershipRepository.findFirstByBusinessIdAndRoleAndActiveTrue(
                nullable(Long.class), eq(EmployeeRole.ADMIN))).thenReturn(Optional.of(membership));

        lenient().when(employeeRepository.findByIdAndActiveTrue(nullable(Long.class)))
                .thenReturn(Optional.of(manager));

        lenient().when(ownerRepository.findByIdAndActiveFalse(nullable(Long.class)))
                .thenReturn(Optional.of(owner));

        lenient().when(ownerRepository.existsByEmailIgnoreCase(anyString()))
                .thenReturn(false);

        lenient().when(passwordEncoder.encode(PASSWORD)).thenReturn("new-bcrypt-password-hash");
    }

    @Test
    void successfulActivationPreservesManagerPinHash() {
        when(passwordEncoder.matches(PIN, PIN_HASH)).thenReturn(true);

        var response = service.activate(new OwnerActivationRequest(
                PIN, "Manager@Example.com", PASSWORD
        ));

        assertTrue(response.active());
        assertEquals("manager@example.com", response.email());
        assertEquals(PIN_HASH, manager.getPinHash());
        assertEquals("new-bcrypt-password-hash", owner.getPasswordHash());
        assertNotNull(owner.getActivatedAt());

        verify(ownerRepository).saveAndFlush(owner);
    }

    @Test
    void incorrectPinIncrementsFailedAttempts() {
        when(passwordEncoder.matches(PIN, PIN_HASH)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.activate(new OwnerActivationRequest(
                        PIN, "Manager@example.com", PASSWORD
                ))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        assertEquals(1, manager.getFailedLoginAttempts());
        verify(ownerRepository, never()).saveAndFlush(any());
    }

    @Test
    void fifthIncorrectPinLocksManagerForFifteenMinutes() {
        when(passwordEncoder.matches(PIN, PIN_HASH)).thenReturn(false);

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThrows(ResponseStatusException.class,
                    () -> service.activate(new OwnerActivationRequest(
                            PIN, "Manager@example.com", PASSWORD
                    )));
        }

        assertEquals(5, manager.getFailedLoginAttempts());
        assertNotNull(manager.getLockedUntil());
        assertTrue(manager.getLockedUntil().isAfter(java.time.Instant.now()));
        verify(ownerRepository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEmailIsRejected() {
        when(passwordEncoder.matches(PIN, PIN_HASH)).thenReturn(true);
        when(ownerRepository.existsByEmailIgnoreCase("manager@example.com"))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.activate(new OwnerActivationRequest(
                        PIN, "Manager@example.com", PASSWORD
                ))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(ownerRepository, never()).saveAndFlush(any());
    }

    @Test
    void alreadyActivatedOwnerCannotBeActivatedAgain() {
        owner.activate("manager@example.com", "existing-password-hash");

        when(passwordEncoder.matches(PIN, PIN_HASH)).thenReturn(true);
        when(ownerRepository.findByIdAndActiveFalse(nullable(Long.class)))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.activate(new OwnerActivationRequest(
                        PIN, "another@example.com", PASSWORD
                ))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }
}
