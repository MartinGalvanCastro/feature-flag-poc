package com.khz.featureflag.spi;

import java.util.Map;

/**
 * Provider- and domain-agnostic evaluation context.
 *
 * <p>The library deliberately knows nothing about any application's user model.
 * Callers translate their own domain (a {@code User}, a tenant, a session...) into
 * a {@code userId} plus a flat map of targeting attributes via {@link #of} or supply
 * {@link #anonymous()} when no identity is available.
 */
public record EvalContext(String userId, Map<String, String> attributes) {

    public EvalContext {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    public static EvalContext anonymous() {
        return new EvalContext(null, Map.of());
    }

    public static EvalContext of(String userId, Map<String, String> attributes) {
        return new EvalContext(userId, attributes);
    }
}
