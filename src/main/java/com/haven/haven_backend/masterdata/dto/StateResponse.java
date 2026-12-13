package com.haven.haven_backend.masterdata.dto;

public record StateResponse(
        Integer id,
        String name,
        String code,
        Integer countryId
) {
}
