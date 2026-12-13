package com.haven.haven_backend.pooling.mapper;

import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.entity.HostelHub;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface HostelMapper {

    HostelResponse toHostelResponse(HostelHub hostel);

    List<HostelResponse> toHostelResponseList(List<HostelHub> hostels);
}
