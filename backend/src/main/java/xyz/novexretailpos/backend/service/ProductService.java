package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.ProductRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.InventoryMovement;
import xyz.novexretailpos.backend.entity.MovementType;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.repository.InventoryMovementRepository;
import xyz.novexretailpos.backend.repository.ProductRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryMovementRepository inventoryMovementRepository;

    public ProductService(
            ProductRepository productRepository,
            InventoryMovementRepository inventoryMovementRepository
    ) {
        this.productRepository = productRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
    }

    @Transactional
    public Product createProduct(Business business, ProductRequest request) {
        String barcode = request.getBarcode();

        if (barcode == null || barcode.isBlank()) {
            barcode = generateUniqueBarcode();
        } else {
            barcode = barcode.trim();

            if (productRepository.existsByBusinessIdAndBarcode(business.getId(), barcode)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Barcode already exists in this business: " + barcode);
            }
        }

        Product product = new Product(
                request.getName(),
                request.getPrice(),
                request.getQuantity(),
                barcode
        );
        product.setBusiness(business);

        Product savedProduct = saveWithBarcodeConflictHandling(product);

        if (savedProduct.getQuantity() > 0) {
            InventoryMovement movement = new InventoryMovement(
                    savedProduct,
                    MovementType.INITIAL_STOCK,
                    savedProduct.getQuantity(),
                    0,
                    savedProduct.getQuantity(),
                    "Initial product stock"
            );
            movement.setBusiness(business);
            inventoryMovementRepository.save(movement);
        }

        return savedProduct;
    }

    public List<Product> getAllProducts(Business business) {
        return productRepository.findByBusinessIdOrderByNameAsc(business.getId());
    }

    public Product getProductById(Business business, Long id) {
        return productRepository.findByIdAndBusinessId(id, business.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found with ID: " + id));
    }

    @Transactional
    public Product updateProduct(Business business, Long id, ProductRequest request) {
        Product existingProduct = getProductById(business, id);

        if (request.getQuantity() != null
                && !request.getQuantity().equals(existingProduct.getQuantity())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stock quantity cannot be changed through product updates. "
                            + "Use the inventory endpoints instead.");
        }

        String barcode = request.getBarcode();

        if (barcode == null || barcode.isBlank()) {
            barcode = existingProduct.getBarcode();
        } else {
            barcode = barcode.trim();

            if (productRepository.existsByBusinessIdAndBarcodeAndIdNot(
                    business.getId(), barcode, id)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Barcode already exists in this business: " + barcode);
            }
        }

        existingProduct.setName(request.getName());
        existingProduct.setPrice(request.getPrice());
        existingProduct.setBarcode(barcode);

        return saveWithBarcodeConflictHandling(existingProduct);
    }

    @Transactional
    public void deleteProduct(Business business, Long id) {
        Product product = getProductById(business, id);

        if (inventoryMovementRepository.existsByProduct_IdAndBusiness_Id(id, business.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product cannot be deleted because it has inventory movement history.");
        }

        productRepository.delete(product);
    }

    private Product saveWithBarcodeConflictHandling(Product product) {
        try {
            return productRepository.save(product);
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception;

            while (cause != null) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && "ux_products_barcode".equals(violation.getConstraintName())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Barcode already exists. Note: today the database enforces "
                                    + "barcode uniqueness globally; two businesses cannot share "
                                    + "a barcode until the V2 migration swaps the index.");
                }

                cause = cause.getCause();
            }

            throw exception;
        }
    }

    private String generateUniqueBarcode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String barcode = generateBarcodeCandidate();

            // Global check on purpose: DB index is still globally unique until V2.
            // Using a business-scoped check here would risk generating a barcode
            // that passes service-layer validation but fails the DB unique index.
            if (!productRepository.existsByBarcode(barcode)) {
                return barcode;
            }
        }

        throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Could not generate a unique barcode. Please try again.");
    }

    private String generateBarcodeCandidate() {
        long number = ThreadLocalRandom.current()
                .nextLong(100000000000L, 1000000000000L);

        String firstTwelveDigits = String.valueOf(number);
        int sum = 0;

        for (int i = 0; i < firstTwelveDigits.length(); i++) {
            int digit = firstTwelveDigits.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }

        int checkDigit = (10 - (sum % 10)) % 10;

        return firstTwelveDigits + checkDigit;
    }
}
