package xyz.novexretailpos.backend.repository;

import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.entity.BusinessEmployeeId;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessEmployeeRepository
        extends JpaRepository<BusinessEmployee, BusinessEmployeeId> {

    Optional<BusinessEmployee> findByBusinessIdAndLoginNameIgnoreCaseAndActiveTrue(
            Long businessId, String loginName);

    Optional<BusinessEmployee> findFirstByBusinessIdAndRoleAndActiveTrue(
            Long businessId, EmployeeRole role);

    Optional<BusinessEmployee> findByBusinessIdAndEmployeeId(
            Long businessId, Long employeeId);

    List<BusinessEmployee> findByBusinessIdOrderByLoginNameAsc(Long businessId);

    List<BusinessEmployee> findByEmployeeId(Long employeeId);

    boolean existsByBusinessIdAndEmployeeId(Long businessId, Long employeeId);

    boolean existsByBusinessIdAndLoginNameIgnoreCase(Long businessId, String loginName);
}
