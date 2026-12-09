package xyz.novexretailpos.backend.dto;

import xyz.novexretailpos.backend.entity.MovementType;
import java.time.Instant;

public record InventoryMovementResponse(
    Long id,
    Long productId,
    String productName,
    String barcode,
    MovementType movementType,
    Integer quantityChange,
    Integer quantityBefore,
    Integer quantityAfter,
    String reason,
    Instant createdAt
) {}
