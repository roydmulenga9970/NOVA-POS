package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.InventoryMovementResponse;
import xyz.novexretailpos.backend.dto.StockAdjustmentRequest;
import xyz.novexretailpos.backend.dto.StockMovementRequest;
import xyz.novexretailpos.backend.dto.StockSummaryResponse;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.InventoryMovement;
import xyz.novexretailpos.backend.entity.MovementType;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.repository.InventoryMovementRepository;
import xyz.novexretailpos.backend.repository.ProductRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryMovementRepository movementRepository;

    public InventoryService(
            ProductRepository productRepository,
            InventoryMovementRepository movementRepository
    ) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public StockSummaryResponse stockIn(
            Business business,
            Long productId,
            StockMovementRequest request
    ) {
        Product product = getProductForUpdate(business, productId);

        int before = product.getQuantity();
        int after;

        try {
            after = Math.addExact(before, request.getQuantity());
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stock quantity exceeds the maximum supported value.");
        }

        return recordMovement(
                business,
                product,
                MovementType.STOCK_IN,
                request.getQuantity(),
                before,
                after,
                request.getReason()
        );
    }

    @Transactional
    public StockSummaryResponse stockOut(
            Business business,
            Long productId,
            StockMovementRequest request
    ) {
        Product product = getProductForUpdate(business, productId);

        int before = product.getQuantity();
        int requested = request.getQuantity();

        if (requested > before) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock. Available quantity: " + before);
        }

        int after = before - requested;

        return recordMovement(
                business,
                product,
                MovementType.STOCK_OUT,
                -requested,
                before,
                after,
                request.getReason()
        );
    }

    @Transactional
    public StockSummaryResponse adjustStock(
            Business business,
            Long productId,
            StockAdjustmentRequest request
    ) {
        Product product = getProductForUpdate(business, productId);

        int before = product.getQuantity();
        int after = request.getNewQuantity();

        if (before == after) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New stock quantity must differ from the current quantity.");
        }

        int change = after - before;

        return recordMovement(
                business,
                product,
                MovementType.ADJUSTMENT,
                change,
                before,
                after,
                request.getReason()
        );
    }

    @Transactional
    public StockSummaryResponse updateLowStockThreshold(
            Business business,
            Long productId,
            int threshold
    ) {
        Product product = getProductForUpdate(business, productId);
        product.setLowStockThreshold(threshold);
        Product saved = productRepository.save(product);
        return toStockSummary(saved);
    }

    @Transactional(readOnly = true)
    public List<InventoryMovementResponse> getMovementHistory(
            Business business,
            Long productId
    ) {
        // Business-scoped lookup first: a product owned by another business
        // is indistinguishable from a missing one (404, no existence leak).
        productRepository.findByIdAndBusinessId(productId, business.getId())
                .orElseThrow(() -> productNotFound(productId));

        return movementRepository
                .findByProduct_IdAndBusiness_IdOrderByCreatedAtDescIdDesc(
                        productId, business.getId())
                .stream()
                .map(this::toMovementResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockSummaryResponse> getLowStockProducts(Business business) {
        return productRepository.findLowStockProductsByBusinessId(business.getId())
                .stream()
                .map(this::toStockSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public StockSummaryResponse getStockSummary(Business business, Long productId) {
        Product product = productRepository.findByIdAndBusinessId(productId, business.getId())
                .orElseThrow(() -> productNotFound(productId));

        return toStockSummary(product);
    }

    private Product getProductForUpdate(Business business, Long productId) {
        return productRepository.findByIdForUpdateAndBusinessId(productId, business.getId())
                .orElseThrow(() -> productNotFound(productId));
    }

    private StockSummaryResponse recordMovement(
            Business business,
            Product product,
            MovementType movementType,
            int change,
            int before,
            int after,
            String reason
    ) {
        product.setQuantity(after);
        Product savedProduct = productRepository.save(product);

        InventoryMovement movement = new InventoryMovement(
                savedProduct,
                movementType,
                change,
                before,
                after,
                reason.trim()
        );
        movement.setBusiness(business);
        movementRepository.save(movement);

        return toStockSummary(savedProduct);
    }

    private StockSummaryResponse toStockSummary(Product product) {
        return new StockSummaryResponse(
                product.getId(),
                product.getName(),
                product.getBarcode(),
                product.getQuantity(),
                product.getLowStockThreshold(),
                product.getQuantity() <= product.getLowStockThreshold()
        );
    }

    private InventoryMovementResponse toMovementResponse(InventoryMovement movement) {
        Product product = movement.getProduct();

        return new InventoryMovementResponse(
                movement.getId(),
                product.getId(),
                product.getName(),
                product.getBarcode(),
                movement.getMovementType(),
                movement.getQuantityChange(),
                movement.getQuantityBefore(),
                movement.getQuantityAfter(),
                movement.getReason(),
                movement.getCreatedAt()
        );
    }

    private ResponseStatusException productNotFound(Long productId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Product not found with ID: " + productId
        );
    }
}
