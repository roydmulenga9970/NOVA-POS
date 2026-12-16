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
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final InventoryMovementRepository movementRepository;
    private final JdbcTemplate jdbcTemplate;

    public SaleService(
            SaleRepository saleRepository,
            ProductRepository productRepository,
            InventoryMovementRepository movementRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public SaleResponse createSale(
            Business business,
            UUID idempotencyKey,
            SaleRequest request
    ) {
        if (request == null || request.getItems() == null
                || request.getItems().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A sale must contain at least one item."
            );
        }

        Set<Long> productIds = new HashSet<>();
        TreeSet<Long> sortedProductIds = new TreeSet<>();
        Map<Long, Integer> canonicalItems = new TreeMap<>();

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
            canonicalItems.put(item.getProductId(), item.getQuantity());
        }

        String requestHash = null;

        if (idempotencyKey != null) {
            requestHash = calculateRequestHash(canonicalItems);

            // Serialize retries for this business/key until this transaction ends.
            jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")) {
                    statement.setString(1, business.getId() + ":" + idempotencyKey);
                    statement.execute();
                }
                return null;
            });

            Sale existingSale = saleRepository
                    .findWithItemsByBusinessIdAndIdempotencyKey(
                            business.getId(),
                            idempotencyKey
                    )
                    .orElse(null);

            if (existingSale != null) {
                if (!requestHash.equals(existingSale.getRequestHash())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "This Idempotency-Key was already used with a different sale payload."
                    );
                }
                return toSaleResponse(existingSale);
            }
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
        if (idempotencyKey != null) {
            sale.setIdempotencyKey(idempotencyKey);
            sale.setRequestHash(requestHash);
        }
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

    private String calculateRequestHash(Map<Long, Integer> canonicalItems) {
        StringBuilder canonical = new StringBuilder();
        canonicalItems.forEach((productId, quantity) ->
                canonical.append(productId).append(':')
                        .append(quantity).append('\n')
        );

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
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
