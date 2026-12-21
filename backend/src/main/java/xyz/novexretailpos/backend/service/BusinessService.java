package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.dto.BusinessSummaryResponse;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.security.BusinessContext;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final BusinessContext businessContext;

    public BusinessService(
            BusinessRepository businessRepository,
            BusinessContext businessContext
    ) {
        this.businessRepository = businessRepository;
        this.businessContext = businessContext;
    }

    @Transactional(readOnly = true)
    public List<BusinessSummaryResponse> getMyBusinesses() {
        Long ownerId = businessContext.getRequiredOwnerId();

        return businessRepository
                .findByOwnerIdAndActiveTrueOrderByNameAsc(ownerId)
                .stream()
                .map(business -> new BusinessSummaryResponse(
                        business.getId(),
                        business.getName()
                ))
                .toList();
    }
}
