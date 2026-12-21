package xyz.novexretailpos.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import xyz.novexretailpos.backend.dto.ProductRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.InventoryMovement;
import xyz.novexretailpos.backend.entity.MovementType;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.repository.InventoryMovementRepository;
import xyz.novexretailpos.backend.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Verifies that ProductService scopes every product operation by business.
 *
 * Companion to ProductController integration tests (future, E.5.9). These
 * tests prove the service layer never calls a globally-scoped repository
 * method for product lookup, listing, or uniqueness checks.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceIsolationTests {

    @Mock private ProductRepository productRepository;
    @Mock private InventoryMovementRepository inventoryMovementRepository;
    @Mock private Business business;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, inventoryMovementRepository);
    }

    private ProductRequest requestWithBarcode(String barcode) {
        ProductRequest request = new ProductRequest();
        request.setName("Test Product");
        request.setPrice(BigDecimal.valueOf(10.0));
        request.setQuantity(5);
        request.setBarcode(barcode);
        return request;
    }

    @Test
    void createProduct_setsBusinessOnProductAndInitialMovement() {
        when(productRepository.existsByBarcode(anyString())).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Product result = productService.createProduct(business, requestWithBarcode(null));

        assertSame(business, result.getBusiness());
        ArgumentCaptor<InventoryMovement> captor =
                ArgumentCaptor.forClass(InventoryMovement.class);
        verify(inventoryMovementRepository).save(captor.capture());
        InventoryMovement movement = captor.getValue();
        assertSame(business, movement.getBusiness());
        assertEquals(MovementType.INITIAL_STOCK, movement.getMovementType());
    }

    @Test
    void createProduct_usesBusinessScopedBarcodeCheckNotGlobal() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.existsByBusinessIdAndBarcode(10L, "12345"))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> productService.createProduct(business, requestWithBarcode("12345"))
        );
        assertEquals(409, ex.getStatusCode().value());
        verify(productRepository, never()).existsByBarcode("12345");
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void getAllProducts_usesBusinessScopedQueryNotFindAll() {
        when(business.getId()).thenReturn(10L);
        List<Product> products = List.of();
        when(productRepository.findByBusinessIdOrderByNameAsc(10L)).thenReturn(products);

        List<Product> result = productService.getAllProducts(business);

        assertSame(products, result);
        verify(productRepository).findByBusinessIdOrderByNameAsc(10L);
        verify(productRepository, never()).findAll();
    }

    @Test
    void getProductById_usesBusinessScopedLookup() {
        when(business.getId()).thenReturn(10L);
        Product product = new Product("A", BigDecimal.ONE, 1, "111");
        when(productRepository.findByIdAndBusinessId(5L, 10L))
                .thenReturn(Optional.of(product));

        Product result = productService.getProductById(business, 5L);

        assertSame(product, result);
        verify(productRepository).findByIdAndBusinessId(5L, 10L);
        verify(productRepository, never()).findById(anyLong());
    }

    @Test
    void getProductById_returns404WhenNotInBusiness() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdAndBusinessId(5L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> productService.getProductById(business, 5L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void updateProduct_usesBusinessScopedBarcodeCheck() {
        when(business.getId()).thenReturn(10L);
        Product existing = new Product("Old", BigDecimal.ONE, 5, "111");
        existing.setBusiness(business);
        when(productRepository.findByIdAndBusinessId(5L, 10L))
                .thenReturn(Optional.of(existing));
        when(productRepository.existsByBusinessIdAndBarcodeAndIdNot(10L, "222", 5L))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> productService.updateProduct(business, 5L, requestWithBarcode("222"))
        );
        assertEquals(409, ex.getStatusCode().value());
        verify(productRepository, never()).existsByBarcodeAndIdNot(eq("222"), anyLong());
    }

    @Test
    void deleteProduct_fetchesBusinessScoped() {
        when(business.getId()).thenReturn(10L);
        Product product = new Product("A", BigDecimal.ONE, 1, "111");
        when(productRepository.findByIdAndBusinessId(5L, 10L))
                .thenReturn(Optional.of(product));
        when(inventoryMovementRepository.existsByProduct_IdAndBusiness_Id(5L, 10L)).thenReturn(false);

        productService.deleteProduct(business, 5L);

        verify(productRepository).findByIdAndBusinessId(5L, 10L);
        verify(productRepository).delete(product);
    }
}
