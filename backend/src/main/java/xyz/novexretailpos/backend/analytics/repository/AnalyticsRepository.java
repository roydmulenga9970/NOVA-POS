package xyz.novexretailpos.backend.analytics.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import xyz.novexretailpos.backend.entity.Sale;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface AnalyticsRepository extends Repository<Sale, Long> {

    interface OverviewProjection {
        BigDecimal getRevenue();
        Long getCompletedSales();
        BigDecimal getAverageSaleValue();
    }

    interface DailySalesProjection {
        LocalDate getSaleDate();
        BigDecimal getRevenue();
        Long getSalesCount();
    }

    interface TopProductProjection {
        Long getProductId();
        String getProductName();
        String getBarcode();
        Long getQuantitySold();
        BigDecimal getRevenue();
    }

    interface InventoryOverviewProjection {
        Long getProductCount();
        Long getTotalUnits();
        BigDecimal getRetailValue();
        Long getLowStockCount();
    }

    interface LowStockProjection {
        Long getProductId();
        String getProductName();
        Integer getQuantity();
        Integer getLowStockThreshold();
    }

    interface PaymentSummaryProjection {
        String getPaymentMethod();
        BigDecimal getRevenue();
        Long getSalesCount();
    }

    interface StockMovementProjection {
        LocalDate getMovementDate();
        String getMovementType();
        Long getQuantityChanged();
        Long getMovementCount();
    }

    @Query(value = """
        SELECT
            COALESCE(SUM(s.total), 0) AS "revenue",
            COUNT(s.id) AS "completedSales",
            COALESCE(AVG(s.total), 0) AS "averageSaleValue"
        FROM sales s
        WHERE s.business_id = :businessId
          AND s.payment_status = 'PAID'
          AND s.created_at >= :startInclusive
          AND s.created_at < :endExclusive
        """, nativeQuery = true)
    OverviewProjection findOverview(
            @Param("businessId") Long businessId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive
    );

    @Query(value = """
        SELECT
            CAST(s.created_at AT TIME ZONE :timezone AS date) AS "saleDate",
            COALESCE(SUM(s.total), 0) AS "revenue",
            COUNT(s.id) AS "salesCount"
        FROM sales s
        WHERE s.business_id = :businessId
          AND s.payment_status = 'PAID'
          AND s.created_at >= :startInclusive
          AND s.created_at < :endExclusive
        GROUP BY "saleDate"
        ORDER BY "saleDate" ASC
        """, nativeQuery = true)
    List<DailySalesProjection> findDailySales(
            @Param("businessId") Long businessId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive,
            @Param("timezone") String timezone
    );

    @Query(value = """
        SELECT
            si.product_id AS "productId",
            (ARRAY_AGG(si.product_name ORDER BY s.created_at DESC, s.id DESC))[1] AS "productName",
            (ARRAY_AGG(si.barcode ORDER BY s.created_at DESC, s.id DESC))[1] AS "barcode",
            SUM(si.quantity) AS "quantitySold",
            SUM(si.line_total) AS "revenue"
        FROM sale_items si
        JOIN sales s ON s.id = si.sale_id
        WHERE s.business_id = :businessId
          AND s.payment_status = 'PAID'
          AND s.created_at >= :startInclusive
          AND s.created_at < :endExclusive
        GROUP BY si.product_id
        ORDER BY SUM(si.quantity) DESC, SUM(si.line_total) DESC, si.product_id ASC
        LIMIT :resultLimit
        """, nativeQuery = true)
    List<TopProductProjection> findTopProducts(
            @Param("businessId") Long businessId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive,
            @Param("resultLimit") int resultLimit
    );

    @Query(value = """
        SELECT
            COUNT(p.id) AS "productCount",
            COALESCE(SUM(p.quantity), 0) AS "totalUnits",
            COALESCE(SUM(p.quantity * p.price), 0) AS "retailValue",
            COUNT(*) FILTER (
                WHERE p.quantity <= p.low_stock_threshold
            ) AS "lowStockCount"
        FROM products p
        WHERE p.business_id = :businessId
        """, nativeQuery = true)
    InventoryOverviewProjection findInventoryOverview(@Param("businessId") Long businessId);

    @Query(value = """
        SELECT
            p.id AS "productId",
            p.name AS "productName",
            p.quantity AS "quantity",
            p.low_stock_threshold AS "lowStockThreshold"
        FROM products p
        WHERE p.business_id = :businessId
          AND p.quantity <= p.low_stock_threshold
        ORDER BY p.quantity ASC, p.name ASC
        """, nativeQuery = true)
    List<LowStockProjection> findLowStockProducts(@Param("businessId") Long businessId);

    @Query(value = """
        SELECT
            s.payment_method AS "paymentMethod",
            COALESCE(SUM(s.total), 0) AS "revenue",
            COUNT(s.id) AS "salesCount"
        FROM sales s
        WHERE s.business_id = :businessId
          AND s.payment_status = 'PAID'
          AND s.created_at >= :startInclusive
          AND s.created_at < :endExclusive
        GROUP BY s.payment_method
        ORDER BY SUM(s.total) DESC, s.payment_method ASC
        """, nativeQuery = true)
    List<PaymentSummaryProjection> findPaymentSummary(
            @Param("businessId") Long businessId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive
    );

    @Query(value = """
        SELECT
            CAST(im.created_at AT TIME ZONE :timezone AS date) AS "movementDate",
            im.movement_type AS "movementType",
            SUM(ABS(im.quantity_change)) AS "quantityChanged",
            COUNT(im.id) AS "movementCount"
        FROM inventory_movements im
        WHERE im.business_id = :businessId
          AND im.created_at >= :startInclusive
          AND im.created_at < :endExclusive
        GROUP BY
            "movementDate",
            im.movement_type
        ORDER BY "movementDate" ASC, "movementType" ASC
        """, nativeQuery = true)
    List<StockMovementProjection> findStockMovements(
            @Param("businessId") Long businessId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive,
            @Param("timezone") String timezone
    );
}
