package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.AuthResponse;
import xyz.novexretailpos.backend.dto.CashierLoginRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.entity.Owner;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.repository.EmployeeRepository;
import xyz.novexretailpos.backend.security.JwtTokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceMembershipTests {

    @Mock BusinessRepository businessRepository;
    @Mock BusinessEmployeeRepository businessEmployeeRepository;
    @Mock EmployeeRepository employeeRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtTokenService jwtTokenService;

    private AuthService service;
    private Business business;
    private BusinessEmployee membership;
    private Employee employee;

    @BeforeEach
    void setUp() {
        service = new AuthService(
                businessRepository,
                businessEmployeeRepository,
                employeeRepository,
                passwordEncoder,
                jwtTokenService
        );

        Owner owner = mock(Owner.class);
        when(owner.isActive()).thenReturn(true);

        business = mock(Business.class);
        when(business.getId()).thenReturn(1L);
        when(business.isActive()).thenReturn(true);
        when(business.getOwner()).thenReturn(owner);

        employee = mock(Employee.class);
    }

    @Test
    void cashierLoginUsesBusinessMembershipLoginNameInResponseAndToken() {
        when(employee.getId()).thenReturn(7L);
        when(employee.isActive()).thenReturn(true);
        when(employee.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(employee.getPinHash()).thenReturn("pin-hash");
        when(employee.getTokenVersion()).thenReturn(0);

        membership = mock(BusinessEmployee.class);
        when(membership.getEmployee()).thenReturn(employee);
        when(membership.getRole()).thenReturn(EmployeeRole.CASHIER);
        when(membership.getLoginName()).thenReturn("Shop-Specific Name");
        when(membership.isActive()).thenReturn(true);

        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(900);

        when(businessRepository.findById(1L)).thenReturn(Optional.of(business));
        when(businessEmployeeRepository
                .findByBusinessIdAndLoginNameIgnoreCaseAndActiveTrue(1L, "Shop-Specific Name"))
                .thenReturn(Optional.of(membership));
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(employee));
        when(passwordEncoder.matches("1234", "pin-hash")).thenReturn(true);
        when(jwtTokenService.issueEmployeeToken(
                7L, "Shop-Specific Name", "CASHIER", 0, 1L
        )).thenReturn(new JwtTokenService.IssuedToken(
                "employee.jwt.token", issuedAt, expiresAt, 900
        ));

        AuthResponse response = service.cashierLogin(
                new CashierLoginRequest(1L, "Shop-Specific Name", "1234")
        );

        assertEquals("Shop-Specific Name", response.name());
        assertEquals("employee.jwt.token", response.accessToken());

        verify(jwtTokenService).issueEmployeeToken(
                7L, "Shop-Specific Name", "CASHIER", 0, 1L
        );
    }

    @Test
    void inactiveMembershipCannotAuthenticate() {
        when(businessRepository.findById(1L)).thenReturn(Optional.of(business));
        when(businessEmployeeRepository
                .findByBusinessIdAndLoginNameIgnoreCaseAndActiveTrue(1L, "Shop-Specific Name"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> service.cashierLogin(
                        new CashierLoginRequest(1L, "Shop-Specific Name", "1234")
                )
        );

        verify(employeeRepository, never()).findById(anyLong());
        verify(jwtTokenService, never()).issueEmployeeToken(
                anyLong(), anyString(), anyString(), anyInt(), anyLong()
        );
    }
}
