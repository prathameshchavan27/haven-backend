package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.enums.HostelStatus;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.pooling.cache.CacheService;
import com.haven.haven_backend.pooling.dto.request.HostelPatchRequest;
import com.haven.haven_backend.pooling.dto.request.HostelRequest;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.entity.HostelHub;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.mapper.HostelMapper;
import com.haven.haven_backend.pooling.repository.HostelRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import com.haven.haven_backend.pooling.strategy.PoolStrategyFactory;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HostelServiceImplTest {

    @Mock private HostelRepository hostelRepository;
    @Mock private PoolRepository poolRepository;
    @Mock private HostelMapper hostelMapper;
    @Mock private PoolStrategyFactory poolStrategyFactory;
    @Mock private CacheService cacheService;

    @InjectMocks
    private HostelServiceImpl hostelService;

    private final UUID hostelExternalId = UUID.randomUUID();
    private final UUID ownerExternalId = UUID.randomUUID();
    private final HostelResponse mapped =
            new HostelResponse(hostelExternalId, "Zostel", "Goa", "zostel-goa-ab12", "ACTIVE");

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    private HostelHub hostel() {
        return HostelHub.builder()
                .id(3L)
                .externalId(hostelExternalId)
                .hostelName("Zostel")
                .cityLocation("Goa")
                .qrSlugKey("zostel-goa-ab12")
                .status(HostelStatus.ACTIVE)
                .ownerId(ownerExternalId)
                .build();
    }

    @Test
    void createHostelSlugifiesNameAndCityAndSetsOwner() {
        UUID ownerId = UUID.randomUUID();
        TestSecurity.authenticateAs(TestSecurity.user(1L, ownerId));
        when(hostelMapper.toHostelResponse(any())).thenReturn(mapped);

        HostelResponse response = hostelService.createHostel(new HostelRequest("  The Blue Door!! ", "North Goa"));

        ArgumentCaptor<HostelHub> saved = ArgumentCaptor.forClass(HostelHub.class);
        verify(hostelRepository).save(saved.capture());
        assertThat(saved.getValue().getHostelName()).isEqualTo("  The Blue Door!! ");
        assertThat(saved.getValue().getOwnerId()).isEqualTo(ownerId);
        assertThat(saved.getValue().getStatus()).isEqualTo(HostelStatus.ACTIVE);
        assertThat(saved.getValue().getQrSlugKey()).matches("the-blue-door-north-goa-[0-9a-f]{4}");
        assertThat(response).isSameAs(mapped);
    }

    @Nested
    class GetById {

        @Test
        void returnsMappedHostel() {
            HostelHub hostel = hostel();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));
            when(hostelMapper.toHostelResponse(hostel)).thenReturn(mapped);

            assertThat(hostelService.getHostelByExternalId(hostelExternalId)).isSameAs(mapped);
        }

        @Test
        void unknownHostelIsNotFound() {
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hostelService.getHostelByExternalId(hostelExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Update {

        @org.junit.jupiter.api.BeforeEach
        void signInAsOwner() {
            TestSecurity.authenticateAs(TestSecurity.user(1L, ownerExternalId));
        }

        @Test
        void updatesOnlyProvidedFieldsAndRegeneratesSlug() {
            HostelHub hostel = hostel();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));

            hostelService.updateHostel(hostelExternalId, new HostelPatchRequest("Moustache", null));

            assertThat(hostel.getHostelName()).isEqualTo("Moustache");
            assertThat(hostel.getCityLocation()).isEqualTo("Goa");
            assertThat(hostel.getQrSlugKey()).matches("moustache-goa-[0-9a-f]{4}");
            verify(cacheService).evict("hostel-board:zostel-goa-ab12");
            verify(hostelRepository).save(hostel);
        }

        @Test
        void updatesCity() {
            HostelHub hostel = hostel();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));

            hostelService.updateHostel(hostelExternalId, new HostelPatchRequest(null, "Manali"));

            assertThat(hostel.getHostelName()).isEqualTo("Zostel");
            assertThat(hostel.getCityLocation()).isEqualTo("Manali");
            assertThat(hostel.getQrSlugKey()).matches("zostel-manali-[0-9a-f]{4}");
        }

        @Test
        void evictsTheSameKeyTheBoardLookupCachesUnder() {
            HostelHub hostel = hostel();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));

            when(cacheService.get(anyString(), eq(HostelResponse.class))).thenReturn(Optional.empty());
            when(hostelRepository.findByQrSlugKey("zostel-goa-ab12")).thenReturn(Optional.of(hostel));

            hostelService.getHostelByQrSlugKey("zostel-goa-ab12");
            hostelService.updateHostel(hostelExternalId, new HostelPatchRequest("Moustache", null));

            ArgumentCaptor<String> cachedKey = ArgumentCaptor.forClass(String.class);
            verify(cacheService).put(cachedKey.capture(), any(), any());
            verify(cacheService).evict(cachedKey.getValue());
        }

        @Test
        void unknownHostelIsNotFound() {
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hostelService.updateHostel(hostelExternalId, new HostelPatchRequest("x", "y")))
                    .isInstanceOf(ResourceNotFoundException.class);
            verifyNoInteractions(cacheService);
        }

        @Test
        void nonOwnerIsForbiddenAndNothingChanges() {
            TestSecurity.authenticateAs(TestSecurity.user(2L, UUID.randomUUID()));
            HostelHub hostel = hostel();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));

            assertThatThrownBy(() -> hostelService.updateHostel(hostelExternalId, new HostelPatchRequest("Moustache", "Manali")))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThat(hostel.getHostelName()).isEqualTo("Zostel");
            assertThat(hostel.getQrSlugKey()).isEqualTo("zostel-goa-ab12");
            verify(hostelRepository, never()).save(any());
            verifyNoInteractions(cacheService);
        }

        @Test
        void unauthenticatedCallerIsForbidden() {
            TestSecurity.clear();
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel()));

            assertThatThrownBy(() -> hostelService.updateHostel(hostelExternalId, new HostelPatchRequest("Moustache", null)))
                    .isInstanceOf(ForbiddenOperationException.class);
            verify(hostelRepository, never()).save(any());
        }
    }

    @Test
    void getAllHostelsReturnsEveryHostelWithoutNeedingLogin() {
        List<HostelHub> hostels = List.of(hostel());
        when(hostelRepository.findAll()).thenReturn(hostels);
        when(hostelMapper.toHostelResponseList(hostels)).thenReturn(List.of(mapped));

        assertThat(hostelService.getAllHostels()).containsExactly(mapped);
    }

    @Nested
    class BoardLookup {

        @Test
        void cacheHitSkipsTheDatabase() {
            when(cacheService.get("hostel-board:zostel-goa-ab12", HostelResponse.class)).thenReturn(Optional.of(mapped));

            assertThat(hostelService.getHostelByQrSlugKey("zostel-goa-ab12")).isSameAs(mapped);
            verifyNoInteractions(hostelRepository);
        }

        @Test
        void cacheMissLoadsFromDatabaseAndCachesForFiveMinutes() {
            HostelHub hostel = hostel();
            when(cacheService.get("hostel-board:zostel-goa-ab12", HostelResponse.class)).thenReturn(Optional.empty());
            when(hostelRepository.findByQrSlugKey("zostel-goa-ab12")).thenReturn(Optional.of(hostel));
            when(hostelMapper.toHostelResponse(hostel)).thenReturn(mapped);

            assertThat(hostelService.getHostelByQrSlugKey("zostel-goa-ab12")).isSameAs(mapped);
            verify(cacheService).put("hostel-board:zostel-goa-ab12", mapped, Duration.ofMinutes(5));
        }

        @Test
        void unknownSlugIsNotFoundAndNotCached() {
            when(cacheService.get("hostel-board:nope", HostelResponse.class)).thenReturn(Optional.empty());
            when(hostelRepository.findByQrSlugKey("nope")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hostelService.getHostelByQrSlugKey("nope"))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(cacheService, never()).put(anyString(), any(), eq(Duration.ofMinutes(5)));
        }
    }

    @Nested
    class PoolsForHostel {

        @Test
        void mapsEachPoolOfTheHostel() {
            HostelHub hostel = hostel();
            Pool pool = Pool.builder()
                    .externalId(UUID.randomUUID())
                    .type(PoolType.TRANSPORT)
                    .hostelHub(hostel)
                    .capacity(4)
                    .filledSeats(1)
                    .status(PoolStatus.OPEN)
                    .build();
            PoolStrategy strategy = org.mockito.Mockito.mock(PoolStrategy.class);
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.of(hostel));
            when(poolRepository.findByHostelHubId(3L)).thenReturn(List.of(pool));
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);

            List<PoolResponse> pools = hostelService.getPoolsForHostel(hostelExternalId);

            assertThat(pools).hasSize(1);
            assertThat(pools.getFirst().hostelHubId()).isEqualTo(hostelExternalId);
            assertThat(pools.getFirst().availableSeats()).isEqualTo(3);
        }

        @Test
        void unknownHostelIsNotFound() {
            when(hostelRepository.findByExternalId(hostelExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hostelService.getPoolsForHostel(hostelExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
