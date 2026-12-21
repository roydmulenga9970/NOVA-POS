package xyz.novexretailpos.backend.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import xyz.novexretailpos.backend.entity.*;
import xyz.novexretailpos.backend.repository.*;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountJwtValidatorTests {

    private OwnerRepository ownerRepository;
    private EmployeeRepository employeeRepository;
    private BusinessRepository businessRepository;
    private BusinessEmployeeRepository membershipRepository;
    private AccountJwtValidator validator;

    private Owner owner;
    private Employee employee;
    private Business business;
    private BusinessEmployee membership;

    @BeforeEach
    void setUp() {
        ownerRepository = mock(OwnerRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        businessRepository = mock(BusinessRepository.class);
        membershipRepository = mock(BusinessEmployeeRepository.class);

        validator = new AccountJwtValidator(
                ownerRepository,
                employeeRepository,
                businessRepository,
                membershipRepository
        );

        owner = new Owner("Manager", "$2a$12$test");
        owner.setActive(true);

        employee = new Employee("Cashier", EmployeeRole.CASHIER, "$2a$12$test");

        business = new Business("ELON'S ELECTRONICS", owner);

        membership = new BusinessEmployee(
                business, employee, "cashier", EmployeeRole.CASHIER
        );
    }

    private Jwt ownerToken(String subject, int version, String role) {
        return tokenBuilder(subject)
                .claim(JwtClaimNames.TYPE, "OWNER")
                .claim(JwtClaimNames.TOKEN_VERSION, version)
                .claim(JwtClaimNames.ROLES, java.util.List.of(role))
                .build();
    }

    private Jwt employeeToken(
            String subject,
            Object businessId,
            int version,
            String role
    ) {
        return tokenBuilder(subject)
                .claim(JwtClaimNames.TYPE, "EMPLOYEE")
                .claim(JwtClaimNames.BUSINESS_ID, businessId)
                .claim(JwtClaimNames.TOKEN_VERSION, version)
                .claim(JwtClaimNames.ROLES, java.util.List.of(role))
                .build();
    }

    private Jwt.Builder tokenBuilder(String subject) {
        Instant now = Instant.now();

        return Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .issuer(JwtClaimNames.ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900));
    }

    private boolean rejected(Jwt jwt) {
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        return result.hasErrors();
    }

    @Test
    void acceptsActiveOwnerWithMatchingTokenVersion() {
        when(ownerRepository.findById(1L)).thenReturn(Optional.of(owner));

        assertFalse(rejected(ownerToken("1", 0, "OWNER")));
    }

    @Test
    void rejectsInactiveOwner() {
        owner.setActive(false);
        when(ownerRepository.findById(1L)).thenReturn(Optional.of(owner));

        assertTrue(rejected(ownerToken("1", 0, "OWNER")));
    }

    @Test
    void rejectsRevokedOwnerTokenVersion() {
        owner.incrementTokenVersion();
        when(ownerRepository.findById(1L)).thenReturn(Optional.of(owner));

        assertTrue(rejected(ownerToken("1", 0, "OWNER")));
    }

    @Test
    void rejectsOwnerTokenWithBusinessId() {
        when(ownerRepository.findById(1L)).thenReturn(Optional.of(owner));

        Jwt jwt = tokenBuilder("1")
                .claim(JwtClaimNames.TYPE, "OWNER")
                .claim(JwtClaimNames.TOKEN_VERSION, 0)
                .claim(JwtClaimNames.ROLES, java.util.List.of("OWNER"))
                .claim(JwtClaimNames.BUSINESS_ID, 1)
                .build();

        assertTrue(rejected(jwt));
    }

    @Test
    void acceptsEmployeeWithActiveBusinessMembership() {
        when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee));
        when(businessRepository.findById(1L)).thenReturn(Optional.of(business));
        when(membershipRepository.findByBusinessIdAndEmployeeId(1L, 2L))
                .thenReturn(Optional.of(membership));

        assertFalse(rejected(employeeToken("2", 1, 0, "CASHIER")));
    }

    @Test
    void rejectsInactiveEmployee() {
        employee.setActive(false);
        stubEmployeeMembership();

        assertTrue(rejected(employeeToken("2", 1, 0, "CASHIER")));
    }

    @Test
    void rejectsRevokedEmployeeTokenVersion() {
        employee.incrementTokenVersion();
        stubEmployeeMembership();

        assertTrue(rejected(employeeToken("2", 1, 0, "CASHIER")));
    }

    @Test
    void rejectsInactiveBusiness() {
        business.setActive(false);
        stubEmployeeMembership();

        assertTrue(rejected(employeeToken("2", 1, 0, "CASHIER")));
    }

    @Test
    void rejectsInactiveMembership() {
        membership.setActive(false);
        stubEmployeeMembership();

        assertTrue(rejected(employeeToken("2", 1, 0, "CASHIER")));
    }

    @Test
    void rejectsRoleThatDoesNotMatchBusinessMembership() {
        stubEmployeeMembership();

        assertTrue(rejected(employeeToken("2", 1, 0, "ADMIN")));
    }

    @Test
    void rejectsEmployeeWithoutMembershipInClaimedBusiness() {
        when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee));
        when(businessRepository.findById(2L)).thenReturn(Optional.of(business));
        when(membershipRepository.findByBusinessIdAndEmployeeId(2L, 2L))
                .thenReturn(Optional.empty());

        assertTrue(rejected(employeeToken("2", 2, 0, "CASHIER")));
    }

    @Test
    void rejectsEmployeeTokenWithoutBusinessId() {
        Jwt jwt = tokenBuilder("2")
                .claim(JwtClaimNames.TYPE, "EMPLOYEE")
                .claim(JwtClaimNames.TOKEN_VERSION, 0)
                .claim(JwtClaimNames.ROLES, java.util.List.of("CASHIER"))
                .build();

        assertTrue(rejected(jwt));
    }

    @Test
    void rejectsUnknownTokenType() {
        Jwt jwt = tokenBuilder("1")
                .claim(JwtClaimNames.TYPE, "UNKNOWN")
                .build();

        assertTrue(rejected(jwt));
    }

    private void stubEmployeeMembership() {
        when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee));
        when(businessRepository.findById(1L)).thenReturn(Optional.of(business));
        when(membershipRepository.findByBusinessIdAndEmployeeId(1L, 2L))
                .thenReturn(Optional.of(membership));
    }
}
