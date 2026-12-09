package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.CreateEmployeeRequest;
import xyz.novexretailpos.backend.dto.EmployeeResponse;
import xyz.novexretailpos.backend.dto.UpdateEmployeeRequest;
import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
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
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public EmployeeResponse createCashier(CreateEmployeeRequest request) {
        String name = normalizeName(request.name());
        validatePin(request.pin());

        if (employeeRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An employee with this name already exists");
        }

        Employee cashier = new Employee(
                name,
                EmployeeRole.CASHIER,
                passwordEncoder.encode(request.pin())
        );

        try {
            return toResponse(employeeRepository.save(cashier));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An employee with this name already exists");
        }
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(Long id) {
        return toResponse(getEmployee(id));
    }

    @Transactional
    public EmployeeResponse updateCashier(
            Long id,
            UpdateEmployeeRequest request
    ) {
        Employee cashier = getEmployee(id);
        ensureCashier(cashier);

        String name = normalizeName(request.name());

        if (employeeRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An employee with this name already exists");
        }

        cashier.setName(name);
        cashier.incrementTokenVersion();

        if (request.pin() != null && !request.pin().isBlank()) {
            validatePin(request.pin());
            cashier.setPinHash(passwordEncoder.encode(request.pin()));
        }

        try {
            return toResponse(employeeRepository.save(cashier));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An employee with this name already exists");
        }
    }

    @Transactional
    public void deactivateCashier(Long id) {
        Employee cashier = getEmployee(id);
        ensureCashier(cashier);

        if (!cashier.isActive()) {
            return;
        }

        cashier.setActive(false);
        cashier.incrementTokenVersion();
        employeeRepository.save(cashier);
    }

    private Employee getEmployee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found with ID: " + id));
    }

    private void ensureCashier(Employee employee) {
        if (employee.getRole() != EmployeeRole.CASHIER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "The Admin account cannot be managed through cashier operations");
        }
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

    private EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getName(),
                employee.getRole().name(),
                employee.isActive(),
                employee.getCreatedAt(),
                employee.getUpdatedAt()
        );
    }
}
