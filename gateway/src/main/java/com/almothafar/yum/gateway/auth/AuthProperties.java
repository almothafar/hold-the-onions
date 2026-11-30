package com.almothafar.yum.gateway.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

import static java.util.Objects.isNull;

// How long a login's access token is accepted, and which paths need no login at all. Who may log in is bound apart, into Users, so that no bean keeps
// the passwords.
@ConfigurationProperties("gateway.auth")
public record AuthProperties(Duration accessTokenLifetime, List<String> publicPaths) {

    public AuthProperties {
        if (isNull(accessTokenLifetime) || !accessTokenLifetime.isPositive()) {
            throw new IllegalArgumentException("gateway.auth.access-token-lifetime must be longer than 0, but is " + accessTokenLifetime);
        }
        if (isNull(publicPaths) || publicPaths.isEmpty()) {
            throw new IllegalArgumentException("gateway.auth.public-paths is missing, but the login at least must be open");
        }
        publicPaths = List.copyOf(publicPaths);
    }
}
