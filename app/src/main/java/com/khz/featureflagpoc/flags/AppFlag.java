package com.khz.featureflagpoc.flags;

import com.khz.featureflag.Flags;

public enum AppFlag {

    FRIENDLY_GREETING("friendly-greeting-enabled"),
    RISKY_FEATURE("risky-feature-enabled"),
    NEW_CHECKOUT("new-checkout-enabled"),
    EXPERIMENT_VARIANT("experiment-variant");

    private final String key;

    AppFlag(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public boolean isActive() {
        return Flags.isEnabled(key);
    }

    public String variant(String defaultValue) {
        return Flags.variant(key, defaultValue);
    }
}
