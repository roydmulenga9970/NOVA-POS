package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.InventoryMovementResponse;
import xyz.novexretailpos.backend.dto.LowStockThresholdRequest;
import xyz.novexretailpos.backend.dto.StockAdjustmentRequest;
import xyz.novexretailpos.backend.dto.StockMovementRequest;
import xyz.novexretailpos.backend.dto.StockSummaryResponse;
import xyz.novexretailpos.backend.service.InventoryService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/{id}/stock-in")
    public ResponseEntity<StockSummaryResponse> stockIn(
            @PathVariable Long id,
            @Valid @RequestBody StockMovementRequest request) {
        return ResponseEntity.ok(inventoryService.stockIn(id, request));
    }

    @PostMapping("/{id}/stock-out")
    public ResponseEntity<StockSummaryResponse> stockOut(
            @PathVariable Long id,
            @Valid @RequestBody StockMovementRequest request) {
        return ResponseEntity.ok(inventoryService.stockOut(id, request));
    }

    @PostMapping("/{id}/adjustment")
    public ResponseEntity<StockSummaryResponse> adjustStock(
            @PathVariable Long id,
            @Valid @RequestBody StockAdjustmentRequest request) {
        return ResponseEntity.ok(inventoryService.adjustStock(id, request));
    }

    @GetMapping("/{id}/movements")
    public ResponseEntity<List<InventoryMovementResponse>> getMovementHistory(
            @PathVariable Long id) {
        return ResponseEntity.ok(inventoryService.getMovementHistory(id));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<StockSummaryResponse>> getLowStockProducts() {
        return ResponseEntity.ok(inventoryService.getLowStockProducts());
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<StockSummaryResponse> getStockSummary(
            @PathVariable Long id) {
        return ResponseEntity.ok(inventoryService.getStockSummary(id));
    }

    @PutMapping("/{id}/low-stock-threshold")
    public ResponseEntity<StockSummaryResponse> updateLowStockThreshold(
            @PathVariable Long id,
            @Valid @RequestBody LowStockThresholdRequest request) {
        return ResponseEntity.ok(
                inventoryService.updateLowStockThreshold(id, request.getThreshold()));
    }
}
