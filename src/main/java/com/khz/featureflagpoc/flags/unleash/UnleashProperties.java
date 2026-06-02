package com.khz.featureflagpoc.flags.unleash;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "featureflags.unleash")
public record UnleashProperties(
        String apiUrl,
        String apiToken,
        String appName,
        String instanceId
) {}
