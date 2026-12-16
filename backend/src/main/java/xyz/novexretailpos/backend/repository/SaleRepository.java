package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Sale;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

    @EntityGraph(attributePaths = "items")
    List<Sale> findByBusinessIdOrderByCreatedAtDescIdDesc(Long businessId);

    @EntityGraph(attributePaths = "items")
    Optional<Sale> findWithItemsByIdAndBusinessId(Long id, Long businessId);

    @EntityGraph(attributePaths = "items")
    Optional<Sale> findWithItemsByBusinessIdAndIdempotencyKey(
            Long businessId,
            UUID idempotencyKey
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sale s WHERE s.id = :id AND s.business.id = :businessId")
    Optional<Sale> findByIdForUpdateAndBusinessId(
            @Param("id") Long id,
            @Param("businessId") Long businessId
    );
}
