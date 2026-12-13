package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // ---- Legacy global-scoped methods ----
    // Still used by InventoryService and SaleService until their Phase E.5.4/E.5.5
    // isolation work lands. Will be removed in a later cleanup commit.
    // ProductService no longer calls any of these.

    boolean existsByBarcode(String barcode);

    boolean existsByBarcodeAndIdNot(String barcode, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT p FROM Product p WHERE p.quantity <= p.lowStockThreshold ORDER BY p.quantity ASC")
    List<Product> findLowStockProducts();

    // ---- Business-scoped methods ----
    // Used by ProductService (Phase E.5.3). Every product lookup, uniqueness
    // check, and listing is filtered by business so one business cannot see
    // or touch another business's products.

    List<Product> findByBusinessIdOrderByNameAsc(Long businessId);

    Optional<Product> findByIdAndBusinessId(Long id, Long businessId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id AND p.business.id = :businessId")
    Optional<Product> findByIdForUpdateAndBusinessId(
            @Param("id") Long id,
            @Param("businessId") Long businessId
    );

    boolean existsByBusinessIdAndBarcode(Long businessId, String barcode);

    boolean existsByBusinessIdAndBarcodeAndIdNot(Long businessId, String barcode, Long id);

    @Query("SELECT p FROM Product p WHERE p.quantity <= p.lowStockThreshold AND p.business.id = :businessId ORDER BY p.quantity ASC")
    List<Product> findLowStockProductsByBusinessId(@Param("businessId") Long businessId);
}
