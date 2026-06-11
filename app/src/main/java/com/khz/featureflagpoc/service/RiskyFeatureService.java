package com.khz.featureflagpoc.service;

import com.khz.featureflag.spi.FeatureFlags;
import com.khz.featureflagpoc.flags.AppFlag;
import com.khz.featureflagpoc.model.User;
import com.khz.featureflagpoc.repository.UserRepository;
import com.khz.featureflagpoc.web.UserContextProvider;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// Pattern: singleton injection (orthodox Spring). FeatureFlags is a constructor dep.
// User context is built explicitly inside the service from a UserRepository lookup.
@Service
@RequiredArgsConstructor
public class RiskyFeatureService {

    private final FeatureFlags flags;
    private final UserRepository users;

    public String execute(String userId) {
        User user = users.findById(userId).orElseThrow(NoSuchElementException::new);
        if (flags.isEnabled(AppFlag.RISKY_FEATURE.key(), UserContextProvider.fromUser(user))) {
            throw new RiskyFeatureBrokenException();
        }
        return "safe fallback response for " + userId;
    }

    public static final class RiskyFeatureBrokenException extends RuntimeException {
        public RiskyFeatureBrokenException() {
            super("simulated downstream failure in the new risky feature");
        }
    }
}
