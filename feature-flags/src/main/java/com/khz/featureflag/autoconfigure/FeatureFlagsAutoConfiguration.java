package com.khz.featureflag.autoconfigure;

import com.khz.featureflag.flagsmith.FlagsmithConfiguration;
import com.khz.featureflag.spi.ContextProvider;
import com.khz.featureflag.spi.EvalContext;
import com.khz.featureflag.spi.FeatureFlags;
import com.khz.featureflag.spi.NoOpFeatureFlags;
import com.khz.featureflag.unleash.UnleashConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

/**
 * Wires the feature-flag library into any Spring Boot application that depends on it.
 *
 * <p>Because the library lives in a different base package than the host's
 * {@code @SpringBootApplication}, component scanning never reaches it. This auto-configuration
 * (registered via {@code META-INF/spring/.../AutoConfiguration.imports}) is the entry point:
 * <ul>
 *   <li>imports the provider configurations, each gated by a Spring profile
 *       ({@code unleash} / {@code flagsmith});</li>
 *   <li>supplies {@link NoOpFeatureFlags} when no provider is active (the {@code default}
 *       profile) and no other {@link FeatureFlags} bean exists;</li>
 *   <li>supplies an anonymous {@link ContextProvider} unless the host application defines
 *       its own (e.g. a request-scoped one);</li>
 *   <li>bridges the resolved beans into the static {@code Flags} facade via
 *       {@link FlagsInitializer}.</li>
 * </ul>
 */
@AutoConfiguration
@Import({UnleashConfiguration.class, FlagsmithConfiguration.class})
public class FeatureFlagsAutoConfiguration {

    @Bean
    @Profile("default")
    @ConditionalOnMissingBean(FeatureFlags.class)
    NoOpFeatureFlags noOpFeatureFlags() {
        return new NoOpFeatureFlags();
    }

    @Bean
    @ConditionalOnMissingBean(ContextProvider.class)
    ContextProvider anonymousContextProvider() {
        return EvalContext::anonymous;
    }

    @Bean
    FlagsInitializer flagsInitializer(FeatureFlags featureFlags, ContextProvider contextProvider) {
        return new FlagsInitializer(featureFlags, contextProvider);
    }
}
