package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Sale;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

    @EntityGraph(attributePaths = "items")
    List<Sale> findAllByOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = "items")
    Optional<Sale> findWithItemsById(Long id);
}
