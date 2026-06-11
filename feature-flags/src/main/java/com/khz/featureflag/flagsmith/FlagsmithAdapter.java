package com.khz.featureflag.flagsmith;

import com.flagsmith.FlagsmithClient;
import com.flagsmith.exceptions.FlagsmithClientError;
import com.flagsmith.models.Flags;
import com.khz.featureflag.spi.EvalContext;
import com.khz.featureflag.spi.FeatureFlags;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class FlagsmithAdapter implements FeatureFlags {

    private final FlagsmithClient flagsmith;

    @Override
    public boolean isEnabled(String key, EvalContext ctx) {
        try {
            Boolean enabled = flagsFor(ctx).isFeatureEnabled(key);
            boolean result = Boolean.TRUE.equals(enabled);
            log.debug("Flagsmith isEnabled({}, user={}) = {}", key, ctx.userId(), result);
            return result;
        } catch (Exception e) {
            log.warn("Flagsmith isEnabled({}) failed: {}", key, e.getMessage());
            return false;
        }
    }

    @Override
    public String variant(String key, String defaultValue, EvalContext ctx) {
        try {
            Object value = flagsFor(ctx).getFeatureValue(key);
            String result = value != null ? value.toString() : defaultValue;
            log.debug("Flagsmith variant({}, user={}) = {}", key, ctx.userId(), result);
            return result;
        } catch (Exception e) {
            log.warn("Flagsmith variant({}) failed: {}", key, e.getMessage());
            return defaultValue;
        }
    }

    // Flagsmith has no anonymous-with-traits concept: with no identifier, the only
    // available call is getEnvironmentFlags(), which evaluates environment-level
    // overrides without traits. Documented SDK contract.
    private Flags flagsFor(EvalContext ctx) throws FlagsmithClientError {
        if (ctx.userId() == null) {
            return flagsmith.getEnvironmentFlags();
        }
        Map<String, Object> traits = new HashMap<>(ctx.attributes());
        return flagsmith.getIdentityFlags(ctx.userId(), traits);
    }
}
