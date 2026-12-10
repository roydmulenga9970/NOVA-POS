package xyz.novexretailpos.backend.analytics.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import xyz.novexretailpos.backend.analytics.dto.*;
import xyz.novexretailpos.backend.analytics.service.AnalyticsService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasRole('ADMIN')")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<OverviewResponse> getOverview(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getOverview(from, to)
        );
    }

    @GetMapping("/sales/daily")
    public ResponseEntity<List<DailySalesResponse>> getDailySales(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getDailySales(from, to)
        );
    }

    @GetMapping("/top-products")
    public ResponseEntity<List<TopProductResponse>> getTopProducts(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            @RequestParam(defaultValue = "10")
            @Min(1)
            @Max(100)
            int limit
    ) {
        return ResponseEntity.ok(
                analyticsService.getTopProducts(from, to, limit)
        );
    }

    @GetMapping("/inventory")
    public ResponseEntity<InventoryOverviewResponse> getInventoryOverview() {
        return ResponseEntity.ok(
                analyticsService.getInventoryOverview()
        );
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<LowStockProductResponse>> getLowStockProducts() {
        return ResponseEntity.ok(
                analyticsService.getLowStockProducts()
        );
    }

    @GetMapping("/payments")
    public ResponseEntity<List<PaymentSummaryResponse>> getPaymentSummary(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getPaymentSummary(from, to)
        );
    }

    @GetMapping("/stock-movements")
    public ResponseEntity<List<StockMovementResponse>> getStockMovements(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getStockMovements(from, to)
        );
    }
}
