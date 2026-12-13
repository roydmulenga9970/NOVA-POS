package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.InventoryMovementResponse;
import xyz.novexretailpos.backend.dto.LowStockThresholdRequest;
import xyz.novexretailpos.backend.dto.StockAdjustmentRequest;
import xyz.novexretailpos.backend.dto.StockMovementRequest;
import xyz.novexretailpos.backend.dto.StockSummaryResponse;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.service.BusinessAccessService;
import xyz.novexretailpos.backend.service.InventoryService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;
    private final BusinessAccessService businessAccessService;

    public InventoryController(
            InventoryService inventoryService,
            BusinessAccessService businessAccessService
    ) {
        this.inventoryService = inventoryService;
        this.businessAccessService = businessAccessService;
    }

    @PostMapping("/{id}/stock-in")
    public ResponseEntity<StockSummaryResponse> stockIn(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @Valid @RequestBody StockMovementRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.stockIn(business, id, request));
    }

    @PostMapping("/{id}/stock-out")
    public ResponseEntity<StockSummaryResponse> stockOut(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @Valid @RequestBody StockMovementRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.stockOut(business, id, request));
    }

    @PostMapping("/{id}/adjustment")
    public ResponseEntity<StockSummaryResponse> adjustStock(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @Valid @RequestBody StockAdjustmentRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.adjustStock(business, id, request));
    }

    @GetMapping("/{id}/movements")
    public ResponseEntity<List<InventoryMovementResponse>> getMovementHistory(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.getMovementHistory(business, id));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<StockSummaryResponse>> getLowStockProducts(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.getLowStockProducts(business));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<StockSummaryResponse> getStockSummary(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(inventoryService.getStockSummary(business, id));
    }

    @PutMapping("/{id}/low-stock-threshold")
    public ResponseEntity<StockSummaryResponse> updateLowStockThreshold(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @Valid @RequestBody LowStockThresholdRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return ResponseEntity.ok(
                inventoryService.updateLowStockThreshold(business, id, request.getThreshold()));
    }
}
