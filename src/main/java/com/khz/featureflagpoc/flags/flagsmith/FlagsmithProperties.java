package com.khz.featureflagpoc.flags.flagsmith;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "featureflags.flagsmith")
public record FlagsmithProperties(String apiUrl, String environmentKey) {}
