package com.khz.featureflagpoc.flags;

import com.khz.featureflagpoc.web.CurrentUserHolder;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class FlagsInitializer {

    private final FeatureFlags featureFlags;
    private final CurrentUserHolder userHolder;

    @PostConstruct
    void init() {
        Flags.initialize(featureFlags, userHolder);
    }
}
