package xyz.novexretailpos.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.security.BusinessContext;
import xyz.novexretailpos.backend.security.TokenType;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests for resolveCurrentBusiness, called directly (not via requireAccess).
 *
 * These cover the eight cases listed in Phase E.5.1 report §5.1. Cases 1, 2,
 * 5, 6, 7, 8 are also exercised indirectly through requireAccess in
 * BusinessAccessServiceTests, but the resolver is a distinct public entry
 * point that future services may call directly, so it gets its own coverage.
 *
 * Cases 3 and 4 (owner without selected business; employee resolving from
 * JWT without header) cannot be reached via requireAccess because its
 * pre-check rejects null/zero IDs before delegating. Those tests exercise
 * genuinely unverified code.
 */
@ExtendWith(MockitoExtension.class)
class BusinessAccessServiceResolverTests {

    @Mock private BusinessRepository businessRepository;
    @Mock private BusinessEmployeeRepository businessEmployeeRepository;
    @Mock private BusinessContext businessContext;
    @Mock private Business business;
    @Mock private BusinessEmployee membership;
    @Mock private Employee employee;

    private BusinessAccessService service;

    @BeforeEach
    void setUp() {
        service = new BusinessAccessService(
                businessRepository,
                businessEmployeeRepository,
                businessContext
        );
    }

    // ---- Case 1: owner accessing an owned business ----
    @Test
    void case1_ownerAccessesOwnedBusiness() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(20L, 10L))
                .thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);

        assertSame(business, service.resolveCurrentBusiness(20L));
    }

    // ---- Case 2: owner attempting another owner's business ----
    @Test
    void case2_ownerAttemptsOtherOwnersBusiness() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(99L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(99L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }

    // ---- Case 3: owner request without a selected business ID ----
    @Test
    void case3_ownerWithoutSelectedBusinessIdIsForbidden() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(null)
        );
        assertEquals(403, ex.getStatusCode().value());
        verifyNoInteractions(businessRepository, businessEmployeeRepository);
    }

    @Test
    void case3b_ownerWithZeroBusinessIdIsForbidden() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(0L)
        );
        assertEquals(403, ex.getStatusCode().value());
        verifyNoInteractions(businessRepository, businessEmployeeRepository);
    }

    @Test
    void case3c_ownerWithNegativeBusinessIdIsForbidden() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(-1L)
        );
        assertEquals(403, ex.getStatusCode().value());
        verifyNoInteractions(businessRepository, businessEmployeeRepository);
    }

    // ---- Case 4: employee resolving business from JWT without header ----
    @Test
    void case4_employeeResolvesFromJwtWithoutHeader() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);
        when(businessRepository.findById(20L)).thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(20L, 30L))
                .thenReturn(Optional.of(membership));
        when(membership.isActive()).thenReturn(true);
        when(membership.getEmployee()).thenReturn(employee);
        when(employee.isActive()).thenReturn(true);

        assertSame(business, service.resolveCurrentBusiness(null));
    }

    // ---- Case 5: employee attempting another business ----
    @Test
    void case5_employeeMismatchedBusinessIdIsNotFound() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(99L)
        );
        assertEquals(404, ex.getStatusCode().value());
        verifyNoInteractions(businessRepository, businessEmployeeRepository);
    }

    // ---- Case 6: inactive business rejection ----
    @Test
    void case6_inactiveBusinessIsDenied() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(20L, 10L))
                .thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(20L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }

    // ---- Case 7: inactive membership rejection ----
    @Test
    void case7_inactiveMembershipIsDenied() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);
        when(businessRepository.findById(20L)).thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(20L, 30L))
                .thenReturn(Optional.of(membership));
        when(membership.isActive()).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(20L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }

    // ---- Case 8: inactive employee rejection ----
    @Test
    void case8_inactiveEmployeeIsDenied() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);
        when(businessRepository.findById(20L)).thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(20L, 30L))
                .thenReturn(Optional.of(membership));
        when(membership.isActive()).thenReturn(true);
        when(membership.getEmployee()).thenReturn(employee);
        when(employee.isActive()).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveCurrentBusiness(20L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }
}
