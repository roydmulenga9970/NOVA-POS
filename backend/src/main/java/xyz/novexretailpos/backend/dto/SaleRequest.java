package xyz.novexretailpos.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class SaleRequest {

    @NotEmpty(message = "A sale must contain at least one item")
    @Valid
    private List<SaleItemRequest> items;

    public SaleRequest() {
    }

    public List<SaleItemRequest> getItems() { return items; }
    public void setItems(List<SaleItemRequest> items) { this.items = items; }
}
