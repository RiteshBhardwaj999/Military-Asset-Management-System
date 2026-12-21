package com.example.militaryassetmanagementsystem.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Typed application settings, bound from {@code app.*} properties / environment variables. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, boolean seedDemoData, String bootstrapAdminPassword) {

    public record Jwt(String secret, long expirationMinutes, String issuer) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
