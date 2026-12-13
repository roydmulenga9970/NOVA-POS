package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryMovementRepository
        extends JpaRepository<InventoryMovement, Long> {

    List<InventoryMovement> findByProduct_IdAndBusiness_IdOrderByCreatedAtDescIdDesc(
            Long productId,
            Long businessId
    );

    boolean existsByProduct_IdAndBusiness_Id(Long productId, Long businessId);
}
