package com.khz.featureflagpoc.repository;

import com.khz.featureflagpoc.model.User;
import java.util.Optional;

public interface UserRepository {

    Optional<User> findById(String id);
}
