package xyz.novexretailpos.backend.analytics.dto;

import java.time.LocalDate;

public record StockMovementResponse(
        LocalDate movementDate,
        String movementType,
        Long quantityChanged,
        Long movementCount
) {}
