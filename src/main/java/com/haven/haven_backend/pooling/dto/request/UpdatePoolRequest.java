package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.VehicleCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Partial update: a null field is left unchanged. An empty string clears an optional text field
 * (pickupLocation, meetingPoint, description, bookingUrl). The pool type, hostel and waypoint can't change.
 * The destination, activity name and location can only change until someone else has requested to join.
 */
public record UpdatePoolRequest(
        @Min(1) Integer capacity,

        // transport
        @Size(max = 150) String pickupLocation,
        @Size(max = 150) String targetDestinationName,
        VehicleCategory vehicleCategory,
        @Future LocalDateTime departureTime,

        // activity
        @Size(max = 150) String activityName,
        @Size(max = 150) String location,
        @Size(max = 150) String meetingPoint,
        @Future LocalDateTime activityTime,
        @Min(1) Integer durationMinutes,
        @DecimalMin("0") BigDecimal pricePerPerson,
        @Size(max = 1000) String description,
        @Size(max = 500) @Pattern(regexp = "|https?://.+", message = "must be an http or https link") String bookingUrl
) {
    public boolean hasTransportFields() {
        return pickupLocation != null || targetDestinationName != null || vehicleCategory != null || departureTime != null;
    }

    public boolean hasActivityFields() {
        return activityName != null || location != null || meetingPoint != null || activityTime != null || durationMinutes != null
                || pricePerPerson != null || description != null || bookingUrl != null;
    }
}
