package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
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
        return request(waypointExternalId, null, departure);
    }

    private CreatePoolRequest request(UUID waypointId, String destinationName, LocalDateTime departure) {
        return new CreatePoolRequest(
                PoolType.TRANSPORT, UUID.randomUUID(), 4, true,
                waypointId, "Main gate", destinationName, VehicleCategory.CAB, departure,
                null, null, null, null, null, null, null, null
        );
    }

    private TransportPoolDetails savedDetails() {
        ArgumentCaptor<TransportPoolDetails> saved = ArgumentCaptor.forClass(TransportPoolDetails.class);
        verify(repository).save(saved.capture());
        return saved.getValue();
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
        // No name given, so the waypoint's name is stored
        assertThat(saved.getValue().getTargetDestinationName()).isEqualTo("Baga Beach");
    }

    @Test
    void createDetailsKeepsGivenNameWithWaypoint() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

        strategy.createDetails(pool, request(waypointExternalId, "  Baga  ", null));

        TransportPoolDetails saved = savedDetails();
        assertThat(saved.getTargetWaypointId()).isEqualTo(9L);
        assertThat(saved.getTargetDestinationName()).isEqualTo("Baga");
    }

    @Test
    void createDetailsWithoutWaypointUsesDestinationName() {
        strategy.createDetails(pool, request(null, "Badrinath", null));

        TransportPoolDetails saved = savedDetails();
        assertThat(saved.getTargetWaypointId()).isNull();
        assertThat(saved.getTargetDestinationName()).isEqualTo("Badrinath");
        verify(waypointRepository, never()).findByExternalId(any());
    }

    @Test
    void createDetailsWithoutWaypointOrNameIsRejected() {
        assertThatThrownBy(() -> strategy.createDetails(pool, request(null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("targetDestinationName is required when no targetWaypointId is given");
        assertThatThrownBy(() -> strategy.createDetails(pool, request(null, "   ", null)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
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
                "Main gate", waypointExternalId, "Baga Beach", "Baga Beach", VehicleCategory.CAB, null);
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
    void getDetailsResponseWithoutWaypointSkipsLookup() {
        TransportPoolDetails details = TransportPoolDetails.builder().poolId(42L).targetDestinationName("Badrinath").build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));

        strategy.getDetailsResponse(pool);

        verify(waypointRepository, never()).findById(any());
        verify(poolMapper).toTransportDetailsResponse(details, null);
    }

    @Test
    void getDetailsResponseThrowsWhenDetailsAreMissing() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.getDetailsResponse(pool))
                .isInstanceOf(NoSuchElementException.class);
    }

    private UpdatePoolRequest transportUpdate(String pickup, String destination, VehicleCategory vehicle, LocalDateTime departure) {
        return new UpdatePoolRequest(null, pickup, destination, vehicle, departure, null, null, null, null, null, null, null, null);
    }

    @Test
    void updateDetailsAppliesGivenFields() {
        TransportPoolDetails details = TransportPoolDetails.builder().poolId(42L).customPickupLocation("Gate")
                .targetDestinationName("Badrinath").vehicleCategory(VehicleCategory.CAB).build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));
        LocalDateTime departure = LocalDateTime.of(2026, 12, 25, 6, 0);

        strategy.updateDetails(pool, transportUpdate(" Bus stand ", " Kedarnath ", VehicleCategory.SCOOTER, departure));

        assertThat(details.getCustomPickupLocation()).isEqualTo("Bus stand");
        assertThat(details.getTargetDestinationName()).isEqualTo("Kedarnath");
        assertThat(details.getVehicleCategory()).isEqualTo(VehicleCategory.SCOOTER);
        assertThat(details.getDepartureTime()).isEqualTo(departure);
    }

    @Test
    void updateDetailsLeavesMissingFieldsAndClearsEmptyPickup() {
        TransportPoolDetails details = TransportPoolDetails.builder().poolId(42L).customPickupLocation("Gate")
                .targetDestinationName("Badrinath").vehicleCategory(VehicleCategory.CAB).build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));

        strategy.updateDetails(pool, transportUpdate("", null, null, null));

        assertThat(details.getCustomPickupLocation()).isNull();
        assertThat(details.getTargetDestinationName()).isEqualTo("Badrinath");
        assertThat(details.getVehicleCategory()).isEqualTo(VehicleCategory.CAB);
    }

    @Test
    void updateDetailsRejectsBlankDestination() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(TransportPoolDetails.builder().build()));

        assertThatThrownBy(() -> strategy.updateDetails(pool, transportUpdate(null, "  ", null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("targetDestinationName can't be blank");
    }

    @Test
    void updateDetailsRejectsActivityFields() {
        UpdatePoolRequest request = new UpdatePoolRequest(
                null, null, null, null, null, "Rafting", null, null, null, null, null, null, null);

        assertThatThrownBy(() -> strategy.updateDetails(pool, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Activity fields can't be set on a TRANSPORT pool");
        verify(repository, never()).findByPoolId(any());
    }

    @Test
    void updateDetailsWithOnlyCapacityDoesNothing() {
        strategy.updateDetails(pool, new UpdatePoolRequest(
                6, null, null, null, null, null, null, null, null, null, null, null, null));

        verify(repository, never()).findByPoolId(any());
    }
}
