package com.khz.featureflag;

import com.khz.featureflag.spi.ContextProvider;
import com.khz.featureflag.spi.EvalContext;
import com.khz.featureflag.spi.FeatureFlags;

/**
 * Static facade for ergonomic flag checks ({@code Flags.isEnabled("key")}) without
 * injecting {@link FeatureFlags} everywhere. The ambient {@link EvalContext} is resolved
 * lazily through the application-supplied {@link ContextProvider}, so the library never
 * needs to know what a "user" is. Wired once at startup by the auto-configuration.
 */
public final class Flags {

    private static volatile FeatureFlags instance;
    private static volatile ContextProvider contextProvider;

    private Flags() {}

    public static void initialize(FeatureFlags impl, ContextProvider provider) {
        instance = impl;
        contextProvider = provider;
    }

    public static boolean isEnabled(String key) {
        return instance().isEnabled(key, currentContext());
    }

    public static String variant(String key, String defaultValue) {
        return instance().variant(key, defaultValue, currentContext());
    }

    private static FeatureFlags instance() {
        FeatureFlags impl = instance;
        if (impl == null) {
            throw new IllegalStateException(
                    "Flags accessed before Spring initialised the FeatureFlags bean");
        }
        return impl;
    }

    private static EvalContext currentContext() {
        ContextProvider provider = contextProvider;
        if (provider == null) {
            return EvalContext.anonymous();
        }
        try {
            EvalContext ctx = provider.currentContext();
            return ctx == null ? EvalContext.anonymous() : ctx;
        } catch (Exception e) {
            return EvalContext.anonymous();
        }
    }
}
