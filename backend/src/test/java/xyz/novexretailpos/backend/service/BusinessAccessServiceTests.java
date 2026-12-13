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

@ExtendWith(MockitoExtension.class)
class BusinessAccessServiceTests {

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private BusinessEmployeeRepository businessEmployeeRepository;

    @Mock
    private BusinessContext businessContext;

    @Mock
    private Business business;

    @Mock
    private BusinessEmployee membership;

    @Mock
    private Employee employee;

    private BusinessAccessService businessAccessService;

    @BeforeEach
    void setUp() {
        businessAccessService = new BusinessAccessService(
                businessRepository,
                businessEmployeeRepository,
                businessContext
        );
    }

    @Test
    void ownerCanAccessTheirOwnActiveBusiness() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(20L, 10L))
                .thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);

        assertSame(business, businessAccessService.requireAccess(20L));

        verify(businessRepository).findByIdAndOwnerId(20L, 10L);
        verifyNoInteractions(businessEmployeeRepository);
    }

    @Test
    void ownerCannotAccessAnotherOwnersBusiness() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(99L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(99L)
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void employeeCanAccessTheirAssignedActiveBusiness() {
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

        assertSame(business, businessAccessService.requireAccess(20L));
    }

    @Test
    void employeeCannotAccessDifferentBusiness() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(99L)
        );

        assertEquals(404, exception.getStatusCode().value());
        verifyNoInteractions(businessRepository, businessEmployeeRepository);
    }

    @Test
    void employeeWithInactiveMembershipIsDenied() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.EMPLOYEE);
        when(businessContext.getRequiredBusinessId()).thenReturn(20L);
        when(businessContext.getRequiredEmployeeId()).thenReturn(30L);
        when(businessRepository.findById(20L)).thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(true);
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(20L, 30L))
                .thenReturn(Optional.of(membership));
        when(membership.isActive()).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(20L)
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void employeeWithInactiveEmployeeAccountIsDenied() {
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

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(20L)
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void inactiveBusinessIsDenied() {
        when(businessContext.getRequiredTokenType()).thenReturn(TokenType.OWNER);
        when(businessContext.getRequiredOwnerId()).thenReturn(10L);
        when(businessRepository.findByIdAndOwnerId(20L, 10L))
                .thenReturn(Optional.of(business));
        when(business.isActive()).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(20L)
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void invalidBusinessIdIsRejected() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> businessAccessService.requireAccess(null)
        );

        assertEquals(403, exception.getStatusCode().value());
        verifyNoInteractions(
                businessContext,
                businessRepository,
                businessEmployeeRepository
        );
    }
}
