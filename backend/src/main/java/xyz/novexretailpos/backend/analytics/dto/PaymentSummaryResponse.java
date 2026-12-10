package xyz.novexretailpos.backend.analytics.dto;

import java.math.BigDecimal;

public record PaymentSummaryResponse(
        String paymentMethod,
        BigDecimal revenue,
        Long salesCount
) {}
