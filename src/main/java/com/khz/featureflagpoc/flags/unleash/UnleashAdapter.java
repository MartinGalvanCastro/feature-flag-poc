package com.khz.featureflagpoc.flags.unleash;

import com.khz.featureflagpoc.flags.EvalContext;
import com.khz.featureflagpoc.flags.FeatureFlags;
import io.getunleash.Unleash;
import io.getunleash.UnleashContext;
import io.getunleash.variant.Variant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("unleash")
@RequiredArgsConstructor
public class UnleashAdapter implements FeatureFlags {

    private final Unleash unleash;

    @Override
    public boolean isEnabled(String key, EvalContext ctx) {
        boolean result = unleash.isEnabled(key, toUnleashContext(ctx));
        log.debug("Unleash isEnabled({}, user={}) = {}", key, ctx.userId(), result);
        return result;
    }

    @Override
    public String variant(String key, String defaultValue, EvalContext ctx) {
        Variant variant = unleash.getVariant(key, toUnleashContext(ctx));
        String result = variant.isEnabled() && !variant.getName().equals(Variant.DISABLED_VARIANT.getName())
                ? variant.getName()
                : defaultValue;
        log.debug("Unleash getVariant({}, user={}) = {} (enabled={})",
                key, ctx.userId(), result, variant.isEnabled());
        return result;
    }

    private UnleashContext toUnleashContext(EvalContext ctx) {
        UnleashContext.Builder builder = UnleashContext.builder();
        if (ctx.userId() != null) {
            builder.userId(ctx.userId());
        }
        ctx.attributes().forEach(builder::addProperty);
        return builder.build();
    }
}
