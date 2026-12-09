package xyz.novexretailpos.backend.dto;

import xyz.novexretailpos.backend.entity.PaymentMethod;
import xyz.novexretailpos.backend.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class SaleResponse {

    private final Long id;
    private final BigDecimal subtotal;
    private final BigDecimal total;
    private final PaymentMethod paymentMethod;
    private final PaymentStatus paymentStatus;
    private final Instant createdAt;
    private final List<SaleItemResponse> items;

    public SaleResponse(
            Long id,
            BigDecimal subtotal,
            BigDecimal total,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            Instant createdAt,
            List<SaleItemResponse> items
    ) {
        this.id = id;
        this.subtotal = subtotal;
        this.total = total;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.createdAt = createdAt;
        this.items = List.copyOf(items);
    }

    public Long getId() { return id; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTotal() { return total; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public List<SaleItemResponse> getItems() { return items; }
}
