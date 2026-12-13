package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Owner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OwnerRepository extends JpaRepository<Owner, Long> {

    Optional<Owner> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
