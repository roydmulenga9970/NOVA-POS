package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.ProductRequest;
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
    public Product createProduct(ProductRequest request) {
        String barcode = request.getBarcode();

        if (barcode == null || barcode.isBlank()) {
            barcode = generateUniqueBarcode();
        } else {
            barcode = barcode.trim();

            if (productRepository.existsByBarcode(barcode)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Barcode already exists: " + barcode);
            }
        }

        Product product = new Product(
                request.getName(),
                request.getPrice(),
                request.getQuantity(),
                barcode
        );

        Product savedProduct = saveWithBarcodeConflictHandling(product);

        if (savedProduct.getQuantity() > 0) {
            inventoryMovementRepository.save(
                    new InventoryMovement(
                            savedProduct,
                            MovementType.INITIAL_STOCK,
                            savedProduct.getQuantity(),
                            0,
                            savedProduct.getQuantity(),
                            "Initial product stock"
                    )
            );
        }

        return savedProduct;
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found with ID: " + id));
    }

    @Transactional
    public Product updateProduct(Long id, ProductRequest request) {
        Product existingProduct = getProductById(id);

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

            if (productRepository.existsByBarcodeAndIdNot(barcode, id)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Barcode already exists: " + barcode);
            }
        }

        existingProduct.setName(request.getName());
        existingProduct.setPrice(request.getPrice());
        existingProduct.setBarcode(barcode);

        return saveWithBarcodeConflictHandling(existingProduct);
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = getProductById(id);

        if (inventoryMovementRepository.existsByProduct_Id(id)) {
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
                            HttpStatus.CONFLICT, "Barcode already exists");
                }

                cause = cause.getCause();
            }

            throw exception;
        }
    }

    private String generateUniqueBarcode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String barcode = generateBarcodeCandidate();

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
