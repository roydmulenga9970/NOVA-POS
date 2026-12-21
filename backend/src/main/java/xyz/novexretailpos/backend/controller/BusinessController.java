package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.BusinessSummaryResponse;
import xyz.novexretailpos.backend.service.BusinessService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/businesses")
@PreAuthorize("hasRole('OWNER')")
public class BusinessController {

    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    @GetMapping
    public List<BusinessSummaryResponse> getMyBusinesses() {
        return businessService.getMyBusinesses();
    }
}
