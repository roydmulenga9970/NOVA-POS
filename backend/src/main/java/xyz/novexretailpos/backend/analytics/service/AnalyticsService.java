package xyz.novexretailpos.backend.analytics.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import xyz.novexretailpos.backend.analytics.dto.*;
import xyz.novexretailpos.backend.analytics.repository.AnalyticsRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Lusaka");

    private static final int MAX_REPORT_DAYS = 366;

    private final AnalyticsRepository analyticsRepository;

    public AnalyticsService(AnalyticsRepository analyticsRepository) {
        this.analyticsRepository = analyticsRepository;
    }

    public OverviewResponse getOverview(LocalDate from, LocalDate to) {
        DateRange range = validateDateRange(from, to);

        AnalyticsRepository.OverviewProjection result =
                analyticsRepository.findOverview(
                        range.startInclusive(),
                        range.endExclusive()
                );

        return new OverviewResponse(
                result.getRevenue(),
                result.getCompletedSales(),
                result.getAverageSaleValue()
        );
    }

    public List<DailySalesResponse> getDailySales(
            LocalDate from,
            LocalDate to
    ) {
        DateRange range = validateDateRange(from, to);

        return analyticsRepository.findDailySales(
                        range.startInclusive(),
                        range.endExclusive(),
                        BUSINESS_ZONE.getId()
                )
                .stream()
                .map(row -> new DailySalesResponse(
                        row.getSaleDate(),
                        row.getRevenue(),
                        row.getSalesCount()
                ))
                .toList();
    }

    public List<TopProductResponse> getTopProducts(
            LocalDate from,
            LocalDate to,
            int limit
    ) {
        DateRange range = validateDateRange(from, to);

        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Top-products limit must be between 1 and 100."
            );
        }

        return analyticsRepository.findTopProducts(
                        range.startInclusive(),
                        range.endExclusive(),
                        limit
                )
                .stream()
                .map(row -> new TopProductResponse(
                        row.getProductId(),
                        row.getProductName(),
                        row.getBarcode(),
                        row.getQuantitySold(),
                        row.getRevenue()
                ))
                .toList();
    }

    public InventoryOverviewResponse getInventoryOverview() {
        AnalyticsRepository.InventoryOverviewProjection result =
                analyticsRepository.findInventoryOverview();

        return new InventoryOverviewResponse(
                result.getProductCount(),
                result.getTotalUnits(),
                result.getRetailValue(),
                result.getLowStockCount()
        );
    }

    public List<LowStockProductResponse> getLowStockProducts() {
        return analyticsRepository.findLowStockProducts()
                .stream()
                .map(row -> new LowStockProductResponse(
                        row.getProductId(),
                        row.getProductName(),
                        row.getQuantity(),
                        row.getLowStockThreshold()
                ))
                .toList();
    }

    public List<PaymentSummaryResponse> getPaymentSummary(
            LocalDate from,
            LocalDate to
    ) {
        DateRange range = validateDateRange(from, to);

        return analyticsRepository.findPaymentSummary(
                        range.startInclusive(),
                        range.endExclusive()
                )
                .stream()
                .map(row -> new PaymentSummaryResponse(
                        row.getPaymentMethod(),
                        row.getRevenue(),
                        row.getSalesCount()
                ))
                .toList();
    }

    public List<StockMovementResponse> getStockMovements(
            LocalDate from,
            LocalDate to
    ) {
        DateRange range = validateDateRange(from, to);

        return analyticsRepository.findStockMovements(
                        range.startInclusive(),
                        range.endExclusive(),
                        BUSINESS_ZONE.getId()
                )
                .stream()
                .map(row -> new StockMovementResponse(
                        row.getMovementDate(),
                        row.getMovementType(),
                        row.getQuantityChanged(),
                        row.getMovementCount()
                ))
                .toList();
    }

    private DateRange validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both from and to dates are required."
            );
        }

        if (to.isBefore(from)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The to date cannot be before the from date."
            );
        }

        if (to.isAfter(LocalDate.now(BUSINESS_ZONE))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Future reporting dates are not allowed."
            );
        }

        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;

        if (days > MAX_REPORT_DAYS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The maximum reporting period is 366 days."
            );
        }

        Instant startInclusive = from
                .atStartOfDay(BUSINESS_ZONE)
                .toInstant();

        Instant endExclusive = to
                .plusDays(1)
                .atStartOfDay(BUSINESS_ZONE)
                .toInstant();

        return new DateRange(startInclusive, endExclusive);
    }

    private record DateRange(
            Instant startInclusive,
            Instant endExclusive
    ) {}
}
