package com.example.rest.webserv.restfulwebservice.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed application settings, bound from {@code app.*} properties.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, RateLimit rateLimit, Seed seed) {

    /** JWT signing settings. The secret must be at least 32 bytes (HS256). */
    public record Jwt(String secret, String issuer, Duration ttl) {
    }

    /** Simple per-client fixed-window rate limit for /api/**. */
    public record RateLimit(boolean enabled, int requestsPerWindow, Duration window) {
    }

    /** Demo data seeding (disable in production). */
    public record Seed(boolean enabled, String adminPassword) {
    }
}
