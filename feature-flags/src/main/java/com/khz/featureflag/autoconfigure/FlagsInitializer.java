package com.khz.featureflag.autoconfigure;

import com.khz.featureflag.Flags;
import com.khz.featureflag.spi.ContextProvider;
import com.khz.featureflag.spi.FeatureFlags;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;

/**
 * Bridges the Spring-managed {@link FeatureFlags} implementation and {@link ContextProvider}
 * into the static {@link Flags} facade at startup. Registered as a bean by the
 * auto-configuration (no component scan reaches this package).
 */
@RequiredArgsConstructor
public class FlagsInitializer {

    private final FeatureFlags featureFlags;
    private final ContextProvider contextProvider;

    @PostConstruct
    void init() {
        Flags.initialize(featureFlags, contextProvider);
    }
}
