package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Business;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessRepository extends JpaRepository<Business, Long> {

    List<Business> findByOwnerIdAndActiveTrueOrderByNameAsc(Long ownerId);

    List<Business> findByOwnerIdOrderByNameAsc(Long ownerId);

    Optional<Business> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<Business> findFirstByNameIgnoreCaseAndActiveTrue(String name);
}
