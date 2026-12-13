package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByNameIgnoreCase(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Employee> findByNameIgnoreCaseAndActiveTrue(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Employee> findFirstByRoleAndActiveTrue(EmployeeRole role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Employee> findByIdAndActiveTrue(Long id);

    boolean existsByRole(EmployeeRole role);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Employee> findAllByOrderByNameAsc();
}
