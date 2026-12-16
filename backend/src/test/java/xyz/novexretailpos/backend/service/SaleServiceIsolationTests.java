package xyz.novexretailpos.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import xyz.novexretailpos.backend.dto.SaleItemRequest;
import xyz.novexretailpos.backend.dto.SaleRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.InventoryMovement;
import xyz.novexretailpos.backend.entity.PaymentStatus;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.entity.Sale;
import xyz.novexretailpos.backend.entity.SaleItem;
import xyz.novexretailpos.backend.repository.InventoryMovementRepository;
import xyz.novexretailpos.backend.repository.ProductRepository;
import xyz.novexretailpos.backend.repository.SaleRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Verifies that SaleService scopes every sale operation by business.
 * Companion to ProductServiceIsolationTests (E.5.3). These tests prove
 * the service layer never calls a globally-scoped repository method for
 * sale lookup, listing, void, or product locking.
 */
@ExtendWith(MockitoExtension.class)
class SaleServiceIsolationTests {

    @Mock private SaleRepository saleRepository;
    @Mock private ProductRepository productRepository;
    @Mock private InventoryMovementRepository movementRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private Business business;

    private SaleService saleService;

    @BeforeEach
    void setUp() {
        saleService = new SaleService(saleRepository, productRepository, movementRepository, jdbcTemplate);
    }

    private SaleRequest singleItemRequest(Long productId, int quantity) {
        SaleRequest request = new SaleRequest();
        SaleItemRequest item = new SaleItemRequest();
        item.setProductId(productId);
        item.setQuantity(quantity);
        request.setItems(List.of(item));
        return request;
    }

    private Product productWithId(Long id, Business business, int quantity) {
        Product p = new Product("Test Product", BigDecimal.TEN, quantity, "123");
        p.setBusiness(business);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    private Sale saleWithId(Long id, Business business, Product product) {
        Sale s = new Sale(BigDecimal.TEN, BigDecimal.TEN);
        s.setBusiness(business);
        ReflectionTestUtils.setField(s, "id", id);
        SaleItem item = new SaleItem(product, product.getName(), product.getBarcode(),
                1, BigDecimal.TEN, BigDecimal.TEN);
        item.setBusiness(business);
        s.addItem(item);
        return s;
    }

    @Test
    void createSale_setsBusinessOnSaleAndMovements() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, business, 100);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(saleRepository.saveAndFlush(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.save(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        saleService.createSale(business, UUID.randomUUID(), singleItemRequest(1L, 2));

        ArgumentCaptor<Sale> saleCaptor = ArgumentCaptor.forClass(Sale.class);
        verify(saleRepository).saveAndFlush(saleCaptor.capture());
        assertSame(business, saleCaptor.getValue().getBusiness());

        ArgumentCaptor<InventoryMovement> mvCaptor = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(mvCaptor.capture());
        assertSame(business, mvCaptor.getValue().getBusiness());
    }

    @Test
    void createSale_setsBusinessOnSaleItems() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, business, 100);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(saleRepository.saveAndFlush(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.save(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        saleService.createSale(business, UUID.randomUUID(), singleItemRequest(1L, 2));

        ArgumentCaptor<Sale> saveCaptor = ArgumentCaptor.forClass(Sale.class);
        verify(saleRepository).save(saveCaptor.capture());
        Sale persisted = saveCaptor.getValue();
        assertFalse(persisted.getItems().isEmpty());
        for (SaleItem item : persisted.getItems()) {
            assertSame(business, item.getBusiness());
        }
    }

    @Test
    void createSale_locksProductsInBusinessScope() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, business, 100);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(saleRepository.saveAndFlush(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.save(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        saleService.createSale(business, UUID.randomUUID(), singleItemRequest(1L, 2));

        verify(productRepository).findByIdForUpdateAndBusinessId(1L, 10L);
    }

    @Test
    void createSale_rejectsProductNotInBusiness() {
        when(business.getId()).thenReturn(10L);
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> saleService.createSale(business, UUID.randomUUID(), singleItemRequest(1L, 2))
        );
        assertEquals(404, ex.getStatusCode().value());
        verify(saleRepository, never()).saveAndFlush(any(Sale.class));
        verify(movementRepository, never()).save(any(InventoryMovement.class));
    }

    @Test
    void voidSale_usesBusinessScopedSaleLock() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, business, 100);
        Sale sale = saleWithId(5L, business, product);
        when(saleRepository.findByIdForUpdateAndBusinessId(5L, 10L))
                .thenReturn(Optional.of(sale));
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.save(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        saleService.voidSale(business, 5L);

        verify(saleRepository).findByIdForUpdateAndBusinessId(5L, 10L);
    }

    @Test
    void voidSale_restoresOnlyInBusinessProducts() {
        when(business.getId()).thenReturn(10L);
        Product product = productWithId(1L, business, 100);
        Sale sale = saleWithId(5L, business, product);
        when(saleRepository.findByIdForUpdateAndBusinessId(5L, 10L))
                .thenReturn(Optional.of(sale));
        when(productRepository.findByIdForUpdateAndBusinessId(1L, 10L))
                .thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.save(any(Sale.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        saleService.voidSale(business, 5L);

        verify(productRepository).findByIdForUpdateAndBusinessId(1L, 10L);

        ArgumentCaptor<InventoryMovement> mvCaptor = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(mvCaptor.capture());
        assertSame(business, mvCaptor.getValue().getBusiness());
    }

    @Test
    void getAllSales_usesBusinessScopedQuery() {
        when(business.getId()).thenReturn(10L);
        when(saleRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(10L))
                .thenReturn(List.of());

        saleService.getAllSales(business);

        verify(saleRepository).findByBusinessIdOrderByCreatedAtDescIdDesc(10L);
    }

    @Test
    void getSaleById_returns404WhenNotInBusiness() {
        when(business.getId()).thenReturn(10L);
        when(saleRepository.findWithItemsByIdAndBusinessId(5L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> saleService.getSaleById(business, 5L)
        );
        assertEquals(404, ex.getStatusCode().value());
    }
}
