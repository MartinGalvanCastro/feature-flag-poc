package com.khz.featureflagpoc.flags.unleash;

import io.getunleash.DefaultUnleash;
import io.getunleash.Unleash;
import io.getunleash.util.UnleashConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("unleash")
@EnableConfigurationProperties(UnleashProperties.class)
class UnleashConfiguration {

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
}
