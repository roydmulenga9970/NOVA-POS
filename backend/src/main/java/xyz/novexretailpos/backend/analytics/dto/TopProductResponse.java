package xyz.novexretailpos.backend.analytics.dto;

import java.math.BigDecimal;

public record TopProductResponse(
        Long productId,
        String productName,
        String barcode,
        Long quantitySold,
        BigDecimal revenue
) {}
