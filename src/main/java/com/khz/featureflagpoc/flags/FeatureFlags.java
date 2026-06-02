package com.khz.featureflagpoc.flags;

public interface FeatureFlags {

    boolean isEnabled(String key, EvalContext ctx);

    String variant(String key, String defaultValue, EvalContext ctx);

    default boolean isEnabled(String key) {
        return isEnabled(key, EvalContext.anonymous());
    }
}
