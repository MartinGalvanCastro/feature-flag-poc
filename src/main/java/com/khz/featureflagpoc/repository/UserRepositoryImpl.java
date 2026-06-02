package com.khz.featureflagpoc.repository;

import com.khz.featureflagpoc.model.User;
import com.khz.featureflagpoc.persistence.UserJpaRepository;
import com.khz.featureflagpoc.persistence.UserMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class UserRepositoryImpl implements UserRepository {

    private final UserJpaRepository jpa;
    private final UserMapper mapper;

    @Override
    public Optional<User> findById(String id) {
        return jpa.findById(id).map(mapper::toDomain);
    }
}
