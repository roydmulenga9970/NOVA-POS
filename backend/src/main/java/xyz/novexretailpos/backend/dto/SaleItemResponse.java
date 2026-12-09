package xyz.novexretailpos.backend.dto;

import java.math.BigDecimal;

public class SaleItemResponse {

    private final Long productId;
    private final String productName;
    private final String barcode;
    private final Integer quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal lineTotal;

    public SaleItemResponse(
            Long productId,
            String productName,
            String barcode,
            Integer quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
        this.productId = productId;
        this.productName = productName;
        this.barcode = barcode;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getBarcode() { return barcode; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
