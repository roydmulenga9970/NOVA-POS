package xyz.novexretailpos.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Verifies that InventoryService scopes every stock operation by business.
 * Companion to ProductServiceIsolationTests (E.5.3) and
 * SaleServiceIsolationTests (E.5.4). A product owned by another business
 * must look exactly like a missing product (404) and must never be modified.
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceIsolationTests {

    @Mock private ProductRepository productRepository;
    @Mock private InventoryMovementRepository movementRepository;
    @Mock private Business business;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(productRepository, movementRepository);
    }

    private Product productWithId(Long id, int quantity) {
        Product product = new Product("Test Product", BigDecimal.TEN, quantity, "123");
        product.setId(id);
        product.setLowStockThreshold(10);
        product.setBusiness(business);
        return product;
    }

    private StockMovementRequest movementRequest(int quantity) {
        StockMovementRequest request = new StockMovementRequest();
        request.setQuantity(quantity);
        request.setReason("test reason");
        return request;
    }

    private StockAdjustmentRequest adjustmentRequest(int newQuantity) {
        StockAdjustmentRequest request = new StockAdjustmentRequest();
        request.setNewQuantity(newQuantity);
        request.setReason("test reason");
        return request;
    }

    private void assertNotFound(ResponseStatusException exception) {
        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void stockIn_locksInBusinessScopeAndSetsBusinessOnMovement() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 5);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        StockSummaryResponse result =
                inventoryService.stockIn(business, 1L, movementRequest(3));

        assertEquals(8, result.quantity());
        ArgumentCaptor<InventoryMovement> captor =
                ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(captor.capture());
        InventoryMovement movement = captor.getValue();
        assertSame(business, movement.getBusiness());
        assertEquals(MovementType.STOCK_IN, movement.getMovementType());
        assertEquals(3, movement.getQuantityChange());
        verify(productRepository, never()).findById(anyLong());
    }

    @Test
    void stockIn_returns404ForProductInAnotherBusiness() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockIn(business, 1L, movementRequest(3)));

        assertNotFound(exception);
        verify(productRepository, never()).save(any(Product.class));
        verifyNoInteractions(movementRepository);
    }

    @Test
    void stockOut_returns404ForProductInAnotherBusiness() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockOut(business, 1L, movementRequest(1)));

        assertNotFound(exception);
        verify(productRepository, never()).save(any(Product.class));
        verifyNoInteractions(movementRepository);
    }

    @Test
    void stockOut_insufficientStockInOwnBusinessReturns409() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 2);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockOut(business, 1L, movementRequest(5)));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(2, product.getQuantity());
        verify(productRepository, never()).save(any(Product.class));
        verifyNoInteractions(movementRepository);
    }

    @Test
    void adjustStock_setsBusinessOnMovementAndReturns404ForOtherBusiness() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 5);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(productRepository.findByIdForUpdateAndBusinessId(2L, 10L))
                .thenReturn(Optional.empty());
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        StockSummaryResponse result =
                inventoryService.adjustStock(business, 1L, adjustmentRequest(9));

        assertEquals(9, result.quantity());
        ArgumentCaptor<InventoryMovement> captor =
                ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(captor.capture());
        assertSame(business, captor.getValue().getBusiness());
        assertEquals(MovementType.ADJUSTMENT, captor.getValue().getMovementType());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.adjustStock(business, 2L, adjustmentRequest(3)));
        assertNotFound(exception);
        verifyNoMoreInteractions(movementRepository);
    }

    @Test
    void updateLowStockThreshold_returns404ForProductInAnotherBusiness() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.updateLowStockThreshold(business, 1L, 20));

        assertNotFound(exception);
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void getStockSummary_usesBusinessScopedLookupAndReturns404ForOtherBusiness() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 4);
        when(productRepository.findByIdAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(productRepository.findByIdAndBusinessId(2L, 10L))
                .thenReturn(Optional.empty());

        StockSummaryResponse result = inventoryService.getStockSummary(business, 1L);
        assertEquals(1L, result.productId());
        assertTrue(result.lowStock());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.getStockSummary(business, 2L));
        assertNotFound(exception);
        verify(productRepository, never()).findById(anyLong());
    }

    @Test
    void getMovementHistory_returns404ForOtherBusinessWithoutQueryingMovements() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdAndBusinessId(1L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.getMovementHistory(business, 1L));

        assertNotFound(exception);
        verifyNoInteractions(movementRepository);
    }

    @Test
    void getMovementHistory_queriesMovementsByProductAndBusiness() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 8);
        when(productRepository.findByIdAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        InventoryMovement movement = new InventoryMovement(
                product, MovementType.STOCK_IN, 3, 5, 8, "restock");
        movement.setBusiness(business);
        when(movementRepository
                .findByProduct_IdAndBusiness_IdOrderByCreatedAtDescIdDesc(1L, 10L))
                .thenReturn(List.of(movement));

        List<InventoryMovementResponse> result =
                inventoryService.getMovementHistory(business, 1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).productId());
        verify(movementRepository)
                .findByProduct_IdAndBusiness_IdOrderByCreatedAtDescIdDesc(1L, 10L);
    }

    @Test
    void getLowStockProducts_usesBusinessScopedQuery() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, 2);
        when(productRepository.findLowStockProductsByBusinessId(10L))
                .thenReturn(List.of(product));

        List<StockSummaryResponse> result = inventoryService.getLowStockProducts(business);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).productId());
        verify(productRepository).findLowStockProductsByBusinessId(10L);
        verify(productRepository, never()).findAll();
    }
}
