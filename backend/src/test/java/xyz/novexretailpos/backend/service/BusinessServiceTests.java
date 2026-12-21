package xyz.novexretailpos.backend.service;

import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.repository.BusinessRepository;
import xyz.novexretailpos.backend.security.BusinessContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BusinessServiceTests {

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private BusinessContext businessContext;

    @InjectMocks
    private BusinessService businessService;

    @Test
    void returnsOnlyBusinessesBelongingToAuthenticatedOwner() {
        Long ownerId = 7L;

        Business business = mock(Business.class);
        when(business.getId()).thenReturn(12L);
        when(business.getName()).thenReturn("ELON'S ELECTRONICS");

        when(businessContext.getRequiredOwnerId()).thenReturn(ownerId);
        when(businessRepository.findByOwnerIdAndActiveTrueOrderByNameAsc(ownerId))
                .thenReturn(List.of(business));

        var result = businessService.getMyBusinesses();

        assertEquals(1, result.size());
        assertEquals(12L, result.get(0).businessId());
        assertEquals("ELON'S ELECTRONICS", result.get(0).name());

        verify(businessRepository)
                .findByOwnerIdAndActiveTrueOrderByNameAsc(ownerId);
    }

    @Test
    void returnsEmptyListWhenOwnerHasNoActiveBusinesses() {
        Long ownerId = 7L;

        when(businessContext.getRequiredOwnerId()).thenReturn(ownerId);
        when(businessRepository.findByOwnerIdAndActiveTrueOrderByNameAsc(ownerId))
                .thenReturn(List.of());

        var result = businessService.getMyBusinesses();

        assertTrue(result.isEmpty());
    }
}
