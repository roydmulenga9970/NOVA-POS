
package xyz.novexretailpos.backend.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private BigDecimal price;

    private Integer quantity;

    private String barcode;

    @Column(name = "low_stock_threshold", nullable = false)
    private Integer lowStockThreshold = 5;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id")
    private Business business;

    protected Product() {
        // Required by JPA
    }

    public Product(String name, BigDecimal price, Integer quantity, String barcode) {
        setName(name);
        setPrice(price);
        setQuantity(quantity);
        setBarcode(barcode);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name cannot be empty");
        }
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be null or negative");
        }
        this.price = price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be null or negative");
        }
        this.quantity = quantity;
    }

    public Integer getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(Integer lowStockThreshold) {
        if (lowStockThreshold == null || lowStockThreshold < 0) {
            throw new IllegalArgumentException(
                "Low-stock threshold cannot be null or negative"
            );
        }
        this.lowStockThreshold = lowStockThreshold;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            throw new IllegalArgumentException("Barcode cannot be empty");
        }
        String trimmed = barcode.trim();
        if (trimmed.length() > 64) {
            throw new IllegalArgumentException("Barcode cannot be longer than 64 characters");
        }
        this.barcode = trimmed;
    }

    @JsonIgnore
    public Business getBusiness() { return business; }
    public void setBusiness(Business business) { this.business = business; }
}
