package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public class LowStockThresholdRequest {

    @NotNull(message = "Low-stock threshold is required")
    @PositiveOrZero(message = "Low-stock threshold cannot be negative")
    private Integer threshold;

    public Integer getThreshold() {
        return threshold;
    }

    public void setThreshold(Integer threshold) {
        this.threshold = threshold;
    }
}
