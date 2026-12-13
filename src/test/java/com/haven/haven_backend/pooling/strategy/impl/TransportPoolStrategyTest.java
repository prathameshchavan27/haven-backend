package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.TransportPoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.TransportPoolDetails;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.TransportPoolDetailsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransportPoolStrategyTest {

    @Mock
    private TransportPoolDetailsRepository repository;

    @Mock
    private PoolMapper poolMapper;

    @Mock
    private WaypointRepository waypointRepository;

    @InjectMocks
    private TransportPoolStrategy strategy;

    private final Pool pool = Pool.builder().id(42L).build();
    private final UUID waypointExternalId = UUID.randomUUID();
    private final Waypoint waypoint = Waypoint.builder().id(9L).externalId(waypointExternalId).locationName("Baga Beach").build();

    private CreatePoolRequest request(LocalDateTime departure) {
        return new CreatePoolRequest(
                PoolType.TRANSPORT, UUID.randomUUID(), 4, true,
                "Main gate", waypointExternalId, VehicleCategory.CAB, departure,
                null, null, null
        );
    }

    @Test
    void handlesTransportType() {
        assertThat(strategy.getType()).isEqualTo(PoolType.TRANSPORT);
    }

    @Test
    void createDetailsResolvesWaypointUuidToItsInternalId() {
        LocalDateTime departure = LocalDateTime.of(2026, 12, 20, 9, 30);
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

        strategy.createDetails(pool, request(departure));

        ArgumentCaptor<TransportPoolDetails> saved = ArgumentCaptor.forClass(TransportPoolDetails.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getPoolId()).isEqualTo(42L);
        assertThat(saved.getValue().getCustomPickupLocation()).isEqualTo("Main gate");
        assertThat(saved.getValue().getTargetWaypointId()).isEqualTo(9L);
        assertThat(saved.getValue().getVehicleCategory()).isEqualTo(VehicleCategory.CAB);
        assertThat(saved.getValue().getDepartureTime()).isEqualTo(departure);
    }

    @Test
    void createDetailsWithUnknownWaypointIsNotFound() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.createDetails(pool, request(null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("resourceName").isEqualTo("WAYPOINT");
        verify(repository, never()).save(any());
    }

    @Test
    void getDetailsResponseIncludesWaypoint() {
        TransportPoolDetails details = TransportPoolDetails.builder().poolId(42L).targetWaypointId(9L).build();
        TransportPoolDetailsResponse response = new TransportPoolDetailsResponse(
                "Main gate", waypointExternalId, "Baga Beach", VehicleCategory.CAB, null);
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));
        when(waypointRepository.findById(9L)).thenReturn(Optional.of(waypoint));
        when(poolMapper.toTransportDetailsResponse(details, waypoint)).thenReturn(response);

        assertThat(strategy.getDetailsResponse(pool)).isSameAs(response);
    }

    @Test
    void getDetailsResponseToleratesDeletedWaypoint() {
        TransportPoolDetails details = TransportPoolDetails.builder().poolId(42L).targetWaypointId(9L).build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));
        when(waypointRepository.findById(9L)).thenReturn(Optional.empty());

        strategy.getDetailsResponse(pool);

        verify(poolMapper).toTransportDetailsResponse(details, null);
    }

    @Test
    void getDetailsResponseThrowsWhenDetailsAreMissing() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.getDetailsResponse(pool))
                .isInstanceOf(NoSuchElementException.class);
    }
}
