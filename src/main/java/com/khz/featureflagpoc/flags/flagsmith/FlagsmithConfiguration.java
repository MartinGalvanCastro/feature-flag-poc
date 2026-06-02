package com.khz.featureflagpoc.flags.flagsmith;

import com.flagsmith.FlagsmithClient;
import com.flagsmith.models.DefaultFlag;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("flagsmith")
@EnableConfigurationProperties(FlagsmithProperties.class)
class FlagsmithConfiguration {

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
}
