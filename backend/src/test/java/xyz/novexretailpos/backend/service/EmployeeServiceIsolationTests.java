package xyz.novexretailpos.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import xyz.novexretailpos.backend.dto.CreateEmployeeRequest;
import xyz.novexretailpos.backend.dto.EmployeeResponse;
import xyz.novexretailpos.backend.dto.UpdateEmployeeRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.EmployeeRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceIsolationTests {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private BusinessEmployeeRepository businessEmployeeRepository;
    @Mock private BusinessAccessService businessAccessService;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Mock private Business business;
    @Mock private BusinessEmployee membership;
    @Mock private Employee employee;

    private EmployeeService employeeService;

    @BeforeEach
    void setUp() {
        employeeService = new EmployeeService(
                employeeRepository,
                businessEmployeeRepository,
                businessAccessService,
                passwordEncoder
        );

        when(business.getId()).thenReturn(10L);
        when(businessAccessService.resolveCurrentBusiness(10L)).thenReturn(business);
    }

    private void mockCashierMembership() {
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(10L, 25L))
                .thenReturn(Optional.of(membership));
        when(membership.getEmployee()).thenReturn(employee);
        when(membership.isActive()).thenReturn(true);
    }

    @Test
    void listEmployees_usesOnlySelectedBusinessMemberships() {
        when(businessEmployeeRepository.findByBusinessIdOrderByLoginNameAsc(10L))
                .thenReturn(List.of());

        List<EmployeeResponse> result = employeeService.getAllEmployees(10L);

        assertTrue(result.isEmpty());
        verify(businessEmployeeRepository)
                .findByBusinessIdOrderByLoginNameAsc(10L);
        verify(businessEmployeeRepository, never()).findByEmployeeId(any());
        verify(employeeRepository, never()).findAllByOrderByNameAsc();
    }

    @Test
    void getEmployeeById_returnsNotFoundWhenEmployeeIsNotInSelectedBusiness() {
        when(businessEmployeeRepository.findByBusinessIdAndEmployeeId(10L, 25L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> employeeService.getEmployeeById(10L, 25L)
        );

        assertEquals(404, exception.getStatusCode().value());
        verify(businessEmployeeRepository)
                .findByBusinessIdAndEmployeeId(10L, 25L);
        verify(employeeRepository, never()).findById(any());
    }

    @Test
    void createCashier_createsEmployeeAndMembershipForSelectedBusiness() {
        when(businessEmployeeRepository
                .existsByBusinessIdAndLoginNameIgnoreCase(10L, "cashier-two"))
                .thenReturn(false);
        when(employeeRepository.existsByNameIgnoreCase("cashier-two"))
                .thenReturn(false);
        when(passwordEncoder.encode("1234")).thenReturn("encoded-pin");
        when(employeeRepository.save(any(Employee.class))).thenReturn(employee);
        when(employee.getId()).thenReturn(26L);
        when(employee.getUpdatedAt()).thenReturn(null);

        when(businessEmployeeRepository.save(any(BusinessEmployee.class)))
                .thenAnswer(invocation -> {
                    BusinessEmployee saved = invocation.getArgument(0);
                    return saved;
                });

        EmployeeResponse response = employeeService.createCashier(
                10L,
                new CreateEmployeeRequest("cashier-two", "1234")
        );

        assertEquals(26L, response.id());
        assertEquals("cashier-two", response.name());
        verify(employeeRepository).save(any(Employee.class));
        verify(businessEmployeeRepository).save(any(BusinessEmployee.class));
    }

    @Test
    void updatePin_incrementsSharedTokenVersion() {
        mockCashierMembership();
        when(membership.getLoginName()).thenReturn("cashier-one");
        when(membership.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(employee.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(businessEmployeeRepository.save(membership)).thenReturn(membership);
        when(passwordEncoder.encode("5678")).thenReturn("new-encoded-pin");

        employeeService.updateCashier(
                10L,
                25L,
                new UpdateEmployeeRequest("cashier-one", "5678")
        );

        verify(employee).setPinHash("new-encoded-pin");
        verify(employee).incrementTokenVersion();
        verify(employeeRepository).save(employee);
        verify(businessEmployeeRepository).save(membership);
    }

    @Test
    void deactivateCashier_deactivatesOnlyBusinessMembership() {
        mockCashierMembership();
        when(membership.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(employee.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(businessEmployeeRepository.save(membership)).thenReturn(membership);

        employeeService.deactivateCashier(10L, 25L);

        verify(membership).setActive(false);
        verify(businessEmployeeRepository).save(membership);
        verify(employee, never()).setActive(false);
    }
}
