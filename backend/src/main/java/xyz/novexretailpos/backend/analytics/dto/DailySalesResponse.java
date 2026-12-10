package xyz.novexretailpos.backend.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySalesResponse(
        LocalDate saleDate,
        BigDecimal revenue,
        Long salesCount
) {}
