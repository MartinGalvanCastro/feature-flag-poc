package com.khz.featureflagpoc.flags;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("default")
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
