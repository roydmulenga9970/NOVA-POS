package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.CreateEmployeeRequest;
import xyz.novexretailpos.backend.dto.EmployeeResponse;
import xyz.novexretailpos.backend.dto.UpdateEmployeeRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.EmployeeRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final BusinessEmployeeRepository businessEmployeeRepository;
    private final BusinessAccessService businessAccessService;
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            BusinessEmployeeRepository businessEmployeeRepository,
            BusinessAccessService businessAccessService,
            PasswordEncoder passwordEncoder
    ) {
        this.employeeRepository = employeeRepository;
        this.businessEmployeeRepository = businessEmployeeRepository;
        this.businessAccessService = businessAccessService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public EmployeeResponse createCashier(
            Long businessId,
            CreateEmployeeRequest request
    ) {
        Business business = businessAccessService.resolveCurrentBusiness(businessId);
        String name = normalizeName(request.name());
        validatePin(request.pin());

        if (businessEmployeeRepository
                .existsByBusinessIdAndLoginNameIgnoreCase(business.getId(), name)) {
            throw conflict("An employee with this login name already exists in this business");
        }

        // V1 still enforces employee-name uniqueness globally.
        if (employeeRepository.existsByNameIgnoreCase(name)) {
            throw conflict("This employee name is already in use. V1 currently requires employee names to be globally unique.");
        }

        Employee employee = new Employee(
                name,
                EmployeeRole.CASHIER,
                passwordEncoder.encode(request.pin())
        );

        try {
            Employee savedEmployee = employeeRepository.save(employee);
            BusinessEmployee membership = new BusinessEmployee(
                    business,
                    savedEmployee,
                    name,
                    EmployeeRole.CASHIER
            );

            businessEmployeeRepository.save(membership);
            return toResponse(membership);
        } catch (DataIntegrityViolationException exception) {
            throw conflict("The employee could not be created because a conflicting employee or membership already exists");
        }
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees(Long businessId) {
        Business business = businessAccessService.resolveCurrentBusiness(businessId);

        return businessEmployeeRepository
                .findByBusinessIdOrderByLoginNameAsc(business.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(Long businessId, Long employeeId) {
        Business business = businessAccessService.resolveCurrentBusiness(businessId);
        return toResponse(getCashierMembership(business.getId(), employeeId));
    }

    @Transactional
    public EmployeeResponse updateCashier(
            Long businessId,
            Long employeeId,
            UpdateEmployeeRequest request
    ) {
        Business business = businessAccessService.resolveCurrentBusiness(businessId);
        BusinessEmployee membership = getCashierMembership(business.getId(), employeeId);

        String name = normalizeName(request.name());

        if (!membership.getLoginName().equalsIgnoreCase(name)
                && businessEmployeeRepository
                .existsByBusinessIdAndLoginNameIgnoreCase(business.getId(), name)) {
            throw conflict("An employee with this login name already exists in this business");
        }

        // The employee identity and PIN are shared across all business memberships.
        // The login name is specific to this business.
        membership.setLoginName(name);

        if (request.pin() != null && !request.pin().isBlank()) {
            validatePin(request.pin());

            Employee employee = membership.getEmployee();
            employee.setPinHash(passwordEncoder.encode(request.pin()));
            employee.incrementTokenVersion();
            employeeRepository.save(employee);
        }

        try {
            return toResponse(businessEmployeeRepository.save(membership));
        } catch (DataIntegrityViolationException exception) {
            throw conflict("An employee with this login name already exists in this business");
        }
    }

    @Transactional
    public void deactivateCashier(Long businessId, Long employeeId) {
        Business business = businessAccessService.resolveCurrentBusiness(businessId);
        BusinessEmployee membership = getCashierMembership(business.getId(), employeeId);

        if (!membership.isActive()) {
            return;
        }

        // Do not deactivate the shared Employee identity. Other businesses may use it.
        membership.setActive(false);
        businessEmployeeRepository.save(membership);
    }

    private BusinessEmployee getCashierMembership(Long businessId, Long employeeId) {
        BusinessEmployee membership = businessEmployeeRepository
                .findByBusinessIdAndEmployeeId(businessId, employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found in this business"));

        if (membership.getRole() != EmployeeRole.CASHIER
                || membership.getEmployee().getRole() != EmployeeRole.CASHIER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "The Admin account cannot be managed through cashier operations");
        }

        return membership;
    }

    private EmployeeResponse toResponse(BusinessEmployee membership) {
        Employee employee = membership.getEmployee();

        return new EmployeeResponse(
                employee.getId(),
                membership.getLoginName(),
                membership.getRole().name(),
                membership.isActive(),
                membership.getCreatedAt(),
                employee.getUpdatedAt()
        );
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Employee name is required");
        }

        String normalized = name.trim();

        if (normalized.length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Employee name cannot exceed 100 characters");
        }

        return normalized;
    }

    private void validatePin(String pin) {
        if (pin == null || pin.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "PIN is required");
        }

        if (pin.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "PIN is too long");
        }
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
