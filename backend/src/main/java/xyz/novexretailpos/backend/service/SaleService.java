package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.SaleItemRequest;
import xyz.novexretailpos.backend.dto.SaleItemResponse;
import xyz.novexretailpos.backend.dto.SaleRequest;
import xyz.novexretailpos.backend.dto.SaleResponse;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.InventoryMovement;
import xyz.novexretailpos.backend.entity.MovementType;
import xyz.novexretailpos.backend.entity.PaymentStatus;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.entity.Sale;
import xyz.novexretailpos.backend.entity.SaleItem;
import xyz.novexretailpos.backend.repository.InventoryMovementRepository;
import xyz.novexretailpos.backend.repository.ProductRepository;
import xyz.novexretailpos.backend.repository.SaleRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final InventoryMovementRepository movementRepository;

    public SaleService(
            SaleRepository saleRepository,
            ProductRepository productRepository,
            InventoryMovementRepository movementRepository
    ) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public SaleResponse createSale(Business business, SaleRequest request) {
        if (request == null || request.getItems() == null
                || request.getItems().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A sale must contain at least one item."
            );
        }

        Set<Long> productIds = new HashSet<>();
        TreeSet<Long> sortedProductIds = new TreeSet<>();

        for (SaleItemRequest item : request.getItems()) {
            if (item == null || item.getProductId() == null
                    || item.getProductId() <= 0
                    || item.getQuantity() == null
                    || item.getQuantity() <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Every sale item must have a valid product ID and positive quantity."
                );
            }

            if (!productIds.add(item.getProductId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A product can only appear once in a sale. Combine its quantities."
                );
            }

            sortedProductIds.add(item.getProductId());
        }

        // Lock products in ascending ID order to reduce deadlock risk.
        // Business-scoped lock: a product in another business looks identical
        // to a nonexistent product here — 404 without information leak.
        Map<Long, Product> lockedProducts = new LinkedHashMap<>();

        for (Long productId : sortedProductIds) {
            Product product = productRepository
                    .findByIdForUpdateAndBusinessId(productId, business.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found with ID: " + productId
                    ));

            lockedProducts.put(productId, product);
        }

        // Validate every requested quantity before changing any stock.
        for (SaleItemRequest item : request.getItems()) {
            Product product = lockedProducts.get(item.getProductId());

            if (item.getQuantity() > product.getQuantity()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for " + product.getName()
                                + ". Available: " + product.getQuantity()
                                + ", requested: " + item.getQuantity()
                );
            }
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        List<SaleItem> saleItems = new ArrayList<>();

        for (SaleItemRequest item : request.getItems()) {
            Product product = lockedProducts.get(item.getProductId());

            BigDecimal unitPrice = product.getPrice();
            BigDecimal lineTotal = unitPrice.multiply(
                    BigDecimal.valueOf(item.getQuantity())
            );

            subtotal = subtotal.add(lineTotal);

            SaleItem saleItem = new SaleItem(
                    product,
                    product.getName(),
                    product.getBarcode(),
                    item.getQuantity(),
                    unitPrice,
                    lineTotal
            );
            saleItem.setBusiness(business);
            saleItems.add(saleItem);
        }

        if (subtotal.precision() > 19) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sale total exceeds the supported monetary limit."
            );
        }

        // Persist the sale first to obtain its database ID.
        Sale sale = new Sale(subtotal, subtotal);
        sale.setBusiness(business);
        sale = saleRepository.saveAndFlush(sale);

        // Attach sale items to the sale.
        for (SaleItem item : saleItems) {
            sale.addItem(item);
        }

        saleRepository.save(sale);

        // Deduct stock and create audit records in the same transaction.
        for (SaleItemRequest item : request.getItems()) {
            Product product = lockedProducts.get(item.getProductId());

            int before = product.getQuantity();
            int after = before - item.getQuantity();

            product.setQuantity(after);
            productRepository.save(product);

            InventoryMovement movement = new InventoryMovement(
                    product,
                    MovementType.STOCK_OUT,
                    -item.getQuantity(),
                    before,
                    after,
                    "Sale #" + sale.getId()
            );
            movement.setBusiness(business);
            movementRepository.save(movement);
        }

        return toSaleResponse(sale);
    }

    @Transactional
    public SaleResponse voidSale(Business business, Long saleId) {
        Sale sale = saleRepository
                .findByIdForUpdateAndBusinessId(saleId, business.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sale not found with ID: " + saleId
                ));

        if (sale.getPaymentStatus() == PaymentStatus.VOIDED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sale " + saleId + " has already been voided."
            );
        }

        // Force-load items inside the transaction while the sale row is locked.
        List<SaleItem> items = sale.getItems();
        if (items.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sale " + saleId + " has no items to void."
            );
        }

        // Lock products in ASCENDING ID order — matches createSale's lock order,
        // which is what prevents deadlock with a concurrent sale creation.
        TreeSet<Long> productIds = new TreeSet<>();
        for (SaleItem item : items) {
            productIds.add(item.getProduct().getId());
        }

        Map<Long, Product> lockedProducts = new LinkedHashMap<>();
        for (Long productId : productIds) {
            Product product = productRepository
                    .findByIdForUpdateAndBusinessId(productId, business.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found with ID: " + productId
                    ));
            lockedProducts.put(productId, product);
        }

        // Restore stock and record audit movements, all in this transaction.
        for (SaleItem item : items) {
            Product product = lockedProducts.get(item.getProduct().getId());

            int before = product.getQuantity();
            int after;
            try {
                after = Math.addExact(before, item.getQuantity());
            } catch (ArithmeticException exception) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Restoring stock for product " + product.getId()
                                + " would exceed the maximum supported quantity."
                );
            }

            product.setQuantity(after);
            productRepository.save(product);

            InventoryMovement movement = new InventoryMovement(
                    product,
                    MovementType.STOCK_IN,
                    item.getQuantity(),
                    before,
                    after,
                    "Void of Sale #" + saleId
            );
            movement.setBusiness(business);
            movementRepository.save(movement);
        }

        sale.markVoided();
        saleRepository.save(sale);

        return toSaleResponse(sale);
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> getAllSales(Business business) {
        return saleRepository
                .findByBusinessIdOrderByCreatedAtDescIdDesc(business.getId())
                .stream()
                .map(this::toSaleResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SaleResponse getSaleById(Business business, Long saleId) {
        Sale sale = saleRepository
                .findWithItemsByIdAndBusinessId(saleId, business.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sale not found with ID: " + saleId
                ));

        return toSaleResponse(sale);
    }

    private SaleResponse toSaleResponse(Sale sale) {
        List<SaleItemResponse> items = sale.getItems()
                .stream()
                .map(item -> new SaleItemResponse(
                        item.getProduct().getId(),
                        item.getProductName(),
                        item.getBarcode(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()
                ))
                .toList();

        return new SaleResponse(
                sale.getId(),
                sale.getSubtotal(),
                sale.getTotal(),
                sale.getPaymentMethod(),
                sale.getPaymentStatus(),
                sale.getCreatedAt(),
                items
        );
    }
}
