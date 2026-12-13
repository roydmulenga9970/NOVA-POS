package xyz.novexretailpos.backend.security;

import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.Owner;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.repository.EmployeeRepository;
import xyz.novexretailpos.backend.repository.OwnerRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
public class AccountJwtValidator implements OAuth2TokenValidator<Jwt> {

    private final OwnerRepository ownerRepository;
    private final EmployeeRepository employeeRepository;
    private final BusinessRepository businessRepository;
    private final BusinessEmployeeRepository businessEmployeeRepository;

    public AccountJwtValidator(
            OwnerRepository ownerRepository,
            EmployeeRepository employeeRepository,
            BusinessRepository businessRepository,
            BusinessEmployeeRepository businessEmployeeRepository
    ) {
        this.ownerRepository = ownerRepository;
        this.employeeRepository = employeeRepository;
        this.businessRepository = businessRepository;
        this.businessEmployeeRepository = businessEmployeeRepository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            String type = jwt.getClaimAsString(JwtClaimNames.TYPE);

            if (TokenType.OWNER.name().equals(type)) {
                return validateOwner(jwt);
            }

            if (TokenType.EMPLOYEE.name().equals(type)) {
                return validateEmployee(jwt);
            }

            return invalidToken();
        } catch (RuntimeException exception) {
            return invalidToken();
        }
    }

    private OAuth2TokenValidatorResult validateOwner(Jwt jwt) {
        if (jwt.getClaims().containsKey(JwtClaimNames.BUSINESS_ID)) {
            return invalidToken();
        }

        Long ownerId = positiveLong(jwt.getSubject());
        Integer tokenVersion = nonNegativeInteger(
                jwt.getClaim(JwtClaimNames.TOKEN_VERSION)
        );

        if (ownerId == null || tokenVersion == null
                || !hasExactlyOneRole(jwt, "OWNER")) {
            return invalidToken();
        }

        Optional<Owner> ownerOptional = ownerRepository.findById(ownerId);

        if (ownerOptional.isEmpty()) {
            return invalidToken();
        }

        Owner owner = ownerOptional.get();

        if (!owner.isActive()
                || owner.getTokenVersion() != tokenVersion) {
            return invalidToken();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private OAuth2TokenValidatorResult validateEmployee(Jwt jwt) {
        Long employeeId = positiveLong(jwt.getSubject());
        Long businessId = positiveLong(
                jwt.getClaim(JwtClaimNames.BUSINESS_ID)
        );
        Integer tokenVersion = nonNegativeInteger(
                jwt.getClaim(JwtClaimNames.TOKEN_VERSION)
        );

        if (employeeId == null || businessId == null || tokenVersion == null) {
            return invalidToken();
        }

        Optional<Employee> employeeOptional =
                employeeRepository.findById(employeeId);

        Optional<Business> businessOptional =
                businessRepository.findById(businessId);

        Optional<BusinessEmployee> membershipOptional =
                businessEmployeeRepository.findByBusinessIdAndEmployeeId(
                        businessId, employeeId
                );

        if (employeeOptional.isEmpty()
                || businessOptional.isEmpty()
                || membershipOptional.isEmpty()) {
            return invalidToken();
        }

        Employee employee = employeeOptional.get();
        Business business = businessOptional.get();
        BusinessEmployee membership = membershipOptional.get();

        if (!employee.isActive()
                || employee.getTokenVersion() != tokenVersion
                || !business.isActive()
                || !membership.isActive()
                || !hasExactlyOneRole(jwt, membership.getRole().name())) {
            return invalidToken();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private boolean hasExactlyOneRole(Jwt jwt, String expectedRole) {
        List<String> roles = jwt.getClaimAsStringList(JwtClaimNames.ROLES);

        return roles != null
                && roles.size() == 1
                && expectedRole.equals(roles.get(0));
    }

    private Long positiveLong(Object value) {
        if (value == null) {
            return null;
        }

        try {
            long parsed = new BigDecimal(value.toString()).longValueExact();
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException | ArithmeticException exception) {
            return null;
        }
    }

    private Integer nonNegativeInteger(Object value) {
        if (value == null) {
            return null;
        }

        try {
            int parsed = new BigDecimal(value.toString()).intValueExact();
            return parsed >= 0 ? parsed : null;
        } catch (NumberFormatException | ArithmeticException exception) {
            return null;
        }
    }

    private OAuth2TokenValidatorResult invalidToken() {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                        "invalid_token",
                        "Account is inactive, membership is invalid, or token is no longer valid.",
                        null
                )
        );
    }
}
