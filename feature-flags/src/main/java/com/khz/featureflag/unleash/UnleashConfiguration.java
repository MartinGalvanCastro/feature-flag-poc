package com.khz.featureflag.unleash;

import io.getunleash.DefaultUnleash;
import io.getunleash.Unleash;
import io.getunleash.util.UnleashConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Activated by the {@code unleash} Spring profile. Imported by the feature-flag
 * auto-configuration, so it does not rely on component scanning.
 */
@Configuration(proxyBeanMethods = false)
@Profile("unleash")
@EnableConfigurationProperties(UnleashProperties.class)
public class UnleashConfiguration {

    @Bean(destroyMethod = "shutdown")
    Unleash unleash(UnleashProperties props) {
        UnleashConfig config = UnleashConfig.builder()
                .appName(props.appName())
                .instanceId(props.instanceId())
                .unleashAPI(props.apiUrl())
                .apiKey(props.apiToken())
                .build();
        return new DefaultUnleash(config);
    }

    @Bean
    UnleashAdapter unleashAdapter(Unleash unleash) {
        return new UnleashAdapter(unleash);
    }
}
