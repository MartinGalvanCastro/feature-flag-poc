package com.khz.featureflag.flagsmith;

import com.flagsmith.FlagsmithClient;
import com.flagsmith.models.DefaultFlag;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Activated by the {@code flagsmith} Spring profile. Imported by the feature-flag
 * auto-configuration, so it does not rely on component scanning.
 */
@Configuration(proxyBeanMethods = false)
@Profile("flagsmith")
@EnableConfigurationProperties(FlagsmithProperties.class)
public class FlagsmithConfiguration {

    @Bean
    FlagsmithClient flagsmithClient(FlagsmithProperties props) {
        return FlagsmithClient.newBuilder()
                .setApiKey(props.environmentKey())
                .withApiUrl(props.apiUrl())
                .setDefaultFlagValueFunction(featureName -> {
                    DefaultFlag flag = new DefaultFlag();
                    flag.setEnabled(false);
                    flag.setValue(null);
                    return flag;
                })
                .build();
    }

    @Bean
    FlagsmithAdapter flagsmithAdapter(FlagsmithClient flagsmith) {
        return new FlagsmithAdapter(flagsmith);
    }
}
