package xyz.novexretailpos.backend.controller;

import jakarta.validation.Valid;
import xyz.novexretailpos.backend.dto.SaleRequest;
import xyz.novexretailpos.backend.dto.SaleResponse;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.service.BusinessAccessService;
import xyz.novexretailpos.backend.service.SaleService;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final SaleService saleService;
    private final BusinessAccessService businessAccessService;

    public SaleController(
            SaleService saleService,
            BusinessAccessService businessAccessService
    ) {
        this.saleService = saleService;
        this.businessAccessService = businessAccessService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse createSale(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID idempotencyKey,
            @Valid @RequestBody SaleRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return saleService.createSale(business, idempotencyKey, request);
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasAnyRole('ADMIN', 'OWNER')")
    public SaleResponse voidSale(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return saleService.voidSale(business, id);
    }

    @GetMapping
    public List<SaleResponse> getAllSales(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return saleService.getAllSales(business);
    }

    @GetMapping("/{id}")
    public SaleResponse getSaleById(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return saleService.getSaleById(business, id);
    }
}
