package com.khz.featureflag.spi;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

/**
 * Default implementation used when no provider profile is active. Every flag reads as its
 * default (disabled / fallback variant). Registered as a bean by the auto-configuration.
 */
@Slf4j
public class NoOpFeatureFlags implements FeatureFlags {

    @PostConstruct
    void announce() {
        log.warn("No provider profile active. NoOpFeatureFlags returns the default for every flag.");
    }

    @Override
    public boolean isEnabled(String key, EvalContext ctx) {
        return false;
    }

    @Override
    public String variant(String key, String defaultValue, EvalContext ctx) {
        return defaultValue;
    }
}
