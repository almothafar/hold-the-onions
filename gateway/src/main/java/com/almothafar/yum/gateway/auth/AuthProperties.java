package com.almothafar.yum.gateway.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

import static java.util.Objects.isNull;

// How long a login's access token is accepted, how long the login itself may go on, how often each client may log in and refresh, and which paths need
// no login at all. Who may log in is bound apart, into Users, so that no bean keeps the passwords.
@ConfigurationProperties("gateway.auth")
public record AuthProperties(
        Duration accessTokenLifetime,
        Duration loginLifetime,
        RateLimit loginRateLimit,
        RateLimit refreshRateLimit,
        List<String> publicPaths) {

    public AuthProperties {
        requireLongerThanZero("gateway.auth.access-token-lifetime", accessTokenLifetime);
        requireLongerThanZero("gateway.auth.login-lifetime", loginLifetime);
        requireSomeRequests("gateway.auth.login-rate-limit", loginRateLimit);
        requireSomeRequests("gateway.auth.refresh-rate-limit", refreshRateLimit);
        if (isNull(publicPaths) || publicPaths.isEmpty()) {
            throw new IllegalArgumentException("gateway.auth.public-paths is missing, but the login at least must be open");
        }
        publicPaths = List.copyOf(publicPaths);
    }

    private static void requireLongerThanZero(String name, Duration lifetime) {
        if (isNull(lifetime) || !lifetime.isPositive()) {
            throw new IllegalArgumentException(name + " must be longer than 0, but is " + lifetime);
        }
    }

    private static void requireSomeRequests(String name, RateLimit limit) {
        if (isNull(limit)) {
            throw new IllegalArgumentException(name + " is missing");
        }
        if (limit.perMinute() < 1 || limit.perDay() < 1) {
            throw new IllegalArgumentException("%s must allow at least 1 a minute and 1 a day, but allows %d a minute and %d a day"
                    .formatted(name, limit.perMinute(), limit.perDay()));
        }
    }

    // How many requests each client may make, a minute and a day.
    public record RateLimit(long perMinute, long perDay) {
    }
}
