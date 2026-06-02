package com.khz.featureflagpoc.persistence;

import com.khz.featureflagpoc.model.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    User toDomain(UserEntity entity);

    UserEntity toEntity(User user);
}
