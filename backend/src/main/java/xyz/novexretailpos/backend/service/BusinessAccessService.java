package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.BusinessEmployee;
import xyz.novexretailpos.backend.repository.BusinessEmployeeRepository;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.security.BusinessContext;
import xyz.novexretailpos.backend.security.TokenType;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BusinessAccessService {

    private final BusinessRepository businessRepository;
    private final BusinessEmployeeRepository businessEmployeeRepository;
    private final BusinessContext businessContext;

    public BusinessAccessService(
            BusinessRepository businessRepository,
            BusinessEmployeeRepository businessEmployeeRepository,
            BusinessContext businessContext
    ) {
        this.businessRepository = businessRepository;
        this.businessEmployeeRepository = businessEmployeeRepository;
        this.businessContext = businessContext;
    }

    @Transactional(readOnly = true)
    public Business requireAccess(Long requestedBusinessId) {
        if (requestedBusinessId == null || requestedBusinessId <= 0) {
            throw forbidden();
        }

        return resolveCurrentBusiness(requestedBusinessId);
    }

    @Transactional(readOnly = true)
    public Business resolveCurrentBusiness(Long requestedBusinessId) {
        TokenType tokenType = businessContext.getRequiredTokenType();

        if (tokenType == TokenType.OWNER) {
            if (requestedBusinessId == null || requestedBusinessId <= 0) {
                throw forbidden();
            }

            Long ownerId = businessContext.getRequiredOwnerId();

            Business business = businessRepository
                    .findByIdAndOwnerId(requestedBusinessId, ownerId)
                    .orElseThrow(this::notFound);

            if (!business.isActive()) {
                throw notFound();
            }

            return business;
        }

        if (tokenType == TokenType.EMPLOYEE) {
            Long tokenBusinessId = businessContext.getRequiredBusinessId();
            Long employeeId = businessContext.getRequiredEmployeeId();

            if (requestedBusinessId != null
                    && !requestedBusinessId.equals(tokenBusinessId)) {
                throw notFound();
            }

            Business business = businessRepository.findById(tokenBusinessId)
                    .orElseThrow(this::notFound);

            if (!business.isActive()) {
                throw notFound();
            }

            BusinessEmployee membership = businessEmployeeRepository
                    .findByBusinessIdAndEmployeeId(tokenBusinessId, employeeId)
                    .orElseThrow(this::notFound);

            if (!membership.isActive()
                    || !membership.getEmployee().isActive()) {
                throw notFound();
            }

            return business;
        }

        throw forbidden();
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Business not found or access denied."
        );
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Access to this business is not permitted."
        );
    }
}
