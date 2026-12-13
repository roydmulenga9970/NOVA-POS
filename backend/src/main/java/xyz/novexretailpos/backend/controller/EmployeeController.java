package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.CreateEmployeeRequest;
import xyz.novexretailpos.backend.dto.EmployeeResponse;
import xyz.novexretailpos.backend.dto.UpdateEmployeeRequest;
import xyz.novexretailpos.backend.service.EmployeeService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
@PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping
    public ResponseEntity<EmployeeResponse> createCashier(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @Valid @RequestBody CreateEmployeeRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeeService.createCashier(businessId, request));
    }

    @GetMapping
    public ResponseEntity<List<EmployeeResponse>> getAllEmployees(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId
    ) {
        return ResponseEntity.ok(employeeService.getAllEmployees(businessId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmployeeResponse> getEmployeeById(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(employeeService.getEmployeeById(businessId, id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EmployeeResponse> updateCashier(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmployeeRequest request
    ) {
        return ResponseEntity.ok(employeeService.updateCashier(businessId, id, request));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivateCashier(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @PathVariable Long id
    ) {
        employeeService.deactivateCashier(businessId, id);
        return ResponseEntity.noContent().build();
    }
}
