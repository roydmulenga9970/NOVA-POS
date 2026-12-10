package xyz.novexretailpos.backend.analytics.dto;

import java.math.BigDecimal;

public record OverviewResponse(
        BigDecimal revenue,
        Long completedSales,
        BigDecimal averageSaleValue
) {}
