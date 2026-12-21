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
@PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<OverviewResponse> getOverview(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getOverview(businessId, from, to)
        );
    }

    @GetMapping("/sales/daily")
    public ResponseEntity<List<DailySalesResponse>> getDailySales(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getDailySales(businessId, from, to)
        );
    }

    @GetMapping("/top-products")
    public ResponseEntity<List<TopProductResponse>> getTopProducts(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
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
                analyticsService.getTopProducts(businessId, from, to, limit)
        );
    }

    @GetMapping("/inventory")
    public ResponseEntity<InventoryOverviewResponse> getInventoryOverview(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId) {
        return ResponseEntity.ok(
                analyticsService.getInventoryOverview(businessId)
        );
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<LowStockProductResponse>> getLowStockProducts(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId) {
        return ResponseEntity.ok(
                analyticsService.getLowStockProducts(businessId)
        );
    }

    @GetMapping("/payments")
    public ResponseEntity<List<PaymentSummaryResponse>> getPaymentSummary(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getPaymentSummary(businessId, from, to)
        );
    }

    @GetMapping("/stock-movements")
    public ResponseEntity<List<StockMovementResponse>> getStockMovements(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to
    ) {
        return ResponseEntity.ok(
                analyticsService.getStockMovements(businessId, from, to)
        );
    }
}
