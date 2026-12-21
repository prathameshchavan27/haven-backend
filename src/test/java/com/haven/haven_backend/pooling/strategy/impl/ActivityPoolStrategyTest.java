package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.ActivityPoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.ActivityPoolDetails;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.ActivityPoolDetailsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityPoolStrategyTest {

    @Mock
    private ActivityPoolDetailsRepository repository;

    @Mock
    private PoolMapper poolMapper;

    @Mock
    private WaypointRepository waypointRepository;

    @InjectMocks
    private ActivityPoolStrategy strategy;

    private final Pool pool = Pool.builder().id(42L).build();
    private final UUID waypointExternalId = UUID.randomUUID();
    private final Waypoint waypoint = Waypoint.builder().id(9L).externalId(waypointExternalId).locationName("Shivpuri").build();
    private final LocalDateTime start = LocalDateTime.of(2026, 12, 22, 7, 0);

    private CreatePoolRequest request(UUID waypointId, String activityName, LocalDateTime activityTime) {
        return request(waypointId, activityName, null, activityTime);
    }

    private CreatePoolRequest request(UUID waypointId, String activityName, String location, LocalDateTime activityTime) {
        return new CreatePoolRequest(
                PoolType.ACTIVITY, UUID.randomUUID(), 6, true,
                waypointId, null, null, null, null,
                activityName, location, "  Hostel lobby ", activityTime, 180, new BigDecimal("1500"),
                "Bring a change of clothes", "https://example.com/rafting"
        );
    }

    private ActivityPoolDetails savedDetails() {
        ArgumentCaptor<ActivityPoolDetails> saved = ArgumentCaptor.forClass(ActivityPoolDetails.class);
        verify(repository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void handlesActivityType() {
        assertThat(strategy.getType()).isEqualTo(PoolType.ACTIVITY);
    }

    @Test
    void createDetailsSavesAllFields() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

        strategy.createDetails(pool, request(waypointExternalId, " Rafting ", start));

        ActivityPoolDetails saved = savedDetails();
        assertThat(saved.getPoolId()).isEqualTo(42L);
        assertThat(saved.getActivityName()).isEqualTo("Rafting");
        // No location given, so the waypoint's name is stored
        assertThat(saved.getLocation()).isEqualTo("Shivpuri");
        assertThat(saved.getTargetWaypointId()).isEqualTo(9L);
        assertThat(saved.getMeetingPoint()).isEqualTo("Hostel lobby");
        assertThat(saved.getActivityTime()).isEqualTo(start);
        assertThat(saved.getDurationMinutes()).isEqualTo(180);
        assertThat(saved.getPricePerPerson()).isEqualByComparingTo("1500");
        assertThat(saved.getDescription()).isEqualTo("Bring a change of clothes");
        assertThat(saved.getBookingUrl()).isEqualTo("https://example.com/rafting");
    }

    @Test
    void createDetailsUsesWaypointNameWhenNameIsMissing() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

        strategy.createDetails(pool, request(waypointExternalId, "  ", start));

        assertThat(savedDetails().getActivityName()).isEqualTo("Shivpuri");
    }

    @Test
    void createDetailsKeepsGivenLocationWithWaypoint() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

        strategy.createDetails(pool, request(waypointExternalId, "Rafting", " Brahmpuri ", start));

        assertThat(savedDetails().getLocation()).isEqualTo("Brahmpuri");
    }

    @Test
    void createDetailsWithoutWaypointUsesGivenNameAndLocation() {
        strategy.createDetails(pool, request(null, "Sunset trek", "Kunjapuri", start));

        ActivityPoolDetails saved = savedDetails();
        assertThat(saved.getActivityName()).isEqualTo("Sunset trek");
        assertThat(saved.getLocation()).isEqualTo("Kunjapuri");
        assertThat(saved.getTargetWaypointId()).isNull();
        verify(waypointRepository, never()).findByExternalId(any());
    }

    @Test
    void createDetailsWithoutWaypointOrNameIsRejected() {
        assertThatThrownBy(() -> strategy.createDetails(pool, request(null, null, start)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("activityName is required when no targetWaypointId is given");
        verify(repository, never()).save(any());
    }

    @Test
    void createDetailsWithoutWaypointOrLocationIsRejected() {
        assertThatThrownBy(() -> strategy.createDetails(pool, request(null, "Sunset trek", " ", start)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("location is required when no targetWaypointId is given");
        verify(repository, never()).save(any());
    }

    @Test
    void createDetailsWithoutActivityTimeIsRejected() {
        assertThatThrownBy(() -> strategy.createDetails(pool, request(null, "Rafting", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("activityTime is required for activity pools");
        verify(repository, never()).save(any());
    }

    @Test
    void createDetailsWithUnknownWaypointIsNotFound() {
        when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.createDetails(pool, request(waypointExternalId, "Rafting", start)))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("resourceName").isEqualTo("WAYPOINT");
        verify(repository, never()).save(any());
    }

    @Test
    void getDetailsResponseIncludesWaypoint() {
        ActivityPoolDetails details = ActivityPoolDetails.builder().poolId(42L).targetWaypointId(9L).build();
        ActivityPoolDetailsResponse response = new ActivityPoolDetailsResponse(
                "Rafting", "Shivpuri", waypointExternalId, "Shivpuri", null, start, null, null, null, null);
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));
        when(waypointRepository.findById(9L)).thenReturn(Optional.of(waypoint));
        when(poolMapper.toActivityDetailsResponse(details, waypoint)).thenReturn(response);

        assertThat(strategy.getDetailsResponse(pool)).isSameAs(response);
    }

    @Test
    void getDetailsResponseWithoutWaypointSkipsLookup() {
        ActivityPoolDetails details = ActivityPoolDetails.builder().poolId(42L).activityName("Sunset trek").build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));

        strategy.getDetailsResponse(pool);

        verify(waypointRepository, never()).findById(any());
        verify(poolMapper).toActivityDetailsResponse(details, null);
    }

    @Test
    void poolWithoutDetailsHasNoDetailsResponse() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.empty());

        assertThat(strategy.getDetailsResponse(pool)).isNull();
        verify(poolMapper, never()).toActivityDetailsResponse(any(), any());
    }

    @Test
    void updateDetailsAppliesGivenFieldsAndClearsEmptyText() {
        ActivityPoolDetails details = ActivityPoolDetails.builder().poolId(42L).activityName("Rafting")
                .meetingPoint("Lobby").activityTime(start).bookingUrl("https://example.com/old").build();
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(details));
        LocalDateTime later = start.plusHours(2);

        strategy.updateDetails(pool, new UpdatePoolRequest(
                null, null, null, null, null,
                " River rafting ", " Brahmpuri ", "", later, 120, new BigDecimal("1200"), " Bring water ", ""));

        assertThat(details.getActivityName()).isEqualTo("River rafting");
        assertThat(details.getLocation()).isEqualTo("Brahmpuri");
        assertThat(details.getMeetingPoint()).isNull();
        assertThat(details.getActivityTime()).isEqualTo(later);
        assertThat(details.getDurationMinutes()).isEqualTo(120);
        assertThat(details.getPricePerPerson()).isEqualByComparingTo("1200");
        assertThat(details.getDescription()).isEqualTo("Bring water");
        assertThat(details.getBookingUrl()).isNull();
    }

    @Test
    void updateDetailsRejectsBlankName() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(ActivityPoolDetails.builder().build()));

        assertThatThrownBy(() -> strategy.updateDetails(pool, new UpdatePoolRequest(
                null, null, null, null, null, " ", null, null, null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("activityName can't be blank");
    }

    @Test
    void updateDetailsRejectsBlankLocation() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.of(ActivityPoolDetails.builder().build()));

        assertThatThrownBy(() -> strategy.updateDetails(pool, new UpdatePoolRequest(
                null, null, null, null, null, null, "", null, null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("location can't be blank");
    }

    @Test
    void updateDetailsRejectsTransportFields() {
        assertThatThrownBy(() -> strategy.updateDetails(pool, new UpdatePoolRequest(
                null, "Gate", null, null, null, null, null, null, null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Transport fields can't be set on an ACTIVITY pool");
        verify(repository, never()).findByPoolId(any());
    }

    @Test
    void updatingPoolWithoutDetailsIsRejected() {
        when(repository.findByPoolId(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.updateDetails(pool, new UpdatePoolRequest(
                null, null, null, null, null, null, null, "Lobby", null, null, null, null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("This pool has no activity details to update.");
    }
}
