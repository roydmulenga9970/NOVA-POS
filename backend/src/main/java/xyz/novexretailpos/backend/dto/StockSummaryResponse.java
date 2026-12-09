package xyz.novexretailpos.backend.dto;

public record StockSummaryResponse(
    Long productId,
    String productName,
    String barcode,
    Integer quantity,
    Integer lowStockThreshold,
    boolean lowStock
) {}
