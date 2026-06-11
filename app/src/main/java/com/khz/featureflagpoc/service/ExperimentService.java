package com.khz.featureflagpoc.service;

import com.khz.featureflag.spi.FeatureFlags;
import com.khz.featureflagpoc.flags.AppFlag;
import com.khz.featureflagpoc.model.User;
import com.khz.featureflagpoc.repository.UserRepository;
import com.khz.featureflagpoc.web.UserContextProvider;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// Pattern: singleton injection with explicit context. Service builds EvalContext
// from a UserRepository lookup and asks the FeatureFlags port for a variant.
@Service
@RequiredArgsConstructor
public class ExperimentService {

    private final FeatureFlags flags;
    private final UserRepository users;

    public String assignVariant(String userId) {
        User user = users.findById(userId).orElseThrow(NoSuchElementException::new);
        return flags.variant(AppFlag.EXPERIMENT_VARIANT.key(), "control", UserContextProvider.fromUser(user));
    }
}
