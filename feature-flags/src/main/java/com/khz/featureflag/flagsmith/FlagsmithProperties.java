package com.khz.featureflag.flagsmith;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Flagsmith connection settings. The API URL defaults to a local docker-compose Flagsmith.
 * {@code environmentKey} has no default on purpose: it is a per-deployment secret that each
 * user generates in their own Flagsmith instance, so it must be supplied by the application
 * ({@code featureflags.flagsmith.environment-key} or an environment variable) — never baked
 * into this shared library.
 */
@ConfigurationProperties(prefix = "featureflags.flagsmith")
public record FlagsmithProperties(
        @DefaultValue("http://localhost:8000/api/v1/") String apiUrl,
        String environmentKey
) {}
