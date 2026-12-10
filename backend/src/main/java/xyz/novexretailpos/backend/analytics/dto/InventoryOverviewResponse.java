package xyz.novexretailpos.backend.analytics.dto;

import java.math.BigDecimal;

public record InventoryOverviewResponse(
        Long productCount,
        Long totalUnits,
        BigDecimal retailValue,
        Long lowStockCount
) {}
