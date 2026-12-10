package xyz.novexretailpos.backend.analytics.dto;

public record LowStockProductResponse(
        Long productId,
        String productName,
        Integer quantity,
        Integer lowStockThreshold
) {}
