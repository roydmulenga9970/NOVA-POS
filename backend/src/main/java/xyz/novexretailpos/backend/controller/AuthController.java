package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.AdminLoginRequest;
import xyz.novexretailpos.backend.dto.AuthResponse;
import xyz.novexretailpos.backend.dto.CashierLoginRequest;
import xyz.novexretailpos.backend.dto.OwnerActivationRequest;
import xyz.novexretailpos.backend.dto.OwnerActivationResponse;
import xyz.novexretailpos.backend.service.AuthService;
import xyz.novexretailpos.backend.service.OwnerActivationService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final OwnerActivationService ownerActivationService;

    public AuthController(
            AuthService authService,
            OwnerActivationService ownerActivationService
    ) {
        this.authService = authService;
        this.ownerActivationService = ownerActivationService;
    }

    @PostMapping("/admin-login")
    public ResponseEntity<AuthResponse> adminLogin(
            @Valid @RequestBody AdminLoginRequest request
    ) {
        return ResponseEntity.ok(authService.adminLogin(request));
    }

    @PostMapping("/cashier-login")
    public ResponseEntity<AuthResponse> cashierLogin(
            @Valid @RequestBody CashierLoginRequest request
    ) {
        return ResponseEntity.ok(authService.cashierLogin(request));
    }

    @PostMapping("/owner-activation")
    public ResponseEntity<OwnerActivationResponse> activateOwner(
            @Valid @RequestBody OwnerActivationRequest request
    ) {
        return ResponseEntity.ok(ownerActivationService.activate(request));
    }
}
