package com.haven.haven_backend.identity.mapper;

import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING) // 💡 Tells MapStruct to generate a Spring @Component bean
public interface IdentityMapper {

    @Mapping(source = "state.name", target = "stateName")
    @Mapping(source = "state.country.name", target = "countryName")
    @Mapping(source = "state.country.isoCode", target = "countryIso")
    @Mapping(target = "travelTags", expression = "java(user.getTravelTags() != null ? new java.util.ArrayList<>(user.getTravelTags()) : null)")
    UserProfileResponse toUserProfileResponse(User user);
}