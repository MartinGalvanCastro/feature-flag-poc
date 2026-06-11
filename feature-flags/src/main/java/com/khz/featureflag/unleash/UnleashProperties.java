package com.khz.featureflag.unleash;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Unleash connection settings. Defaults target a local docker-compose Unleash and the
 * well-known insecure development client token, so the library works out of the box for the
 * POC. Override any value via {@code featureflags.unleash.*} (or an environment variable) in
 * a real deployment.
 */
@ConfigurationProperties(prefix = "featureflags.unleash")
public record UnleashProperties(
        @DefaultValue("http://localhost:4242/api") String apiUrl,
        @DefaultValue("default:development.unleash-insecure-api-token") String apiToken,
        @DefaultValue("feature-flag-poc") String appName,
        @DefaultValue("feature-flag-poc-local") String instanceId
) {}
