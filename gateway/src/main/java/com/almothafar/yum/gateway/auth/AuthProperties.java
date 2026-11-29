package com.almothafar.yum.gateway.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.isNull;

// Who may log in, how long a login's access token is accepted, and which paths need no login at all. The users come from the environment
// (GATEWAY_AUTH_USERS_0_USERNAME, GATEWAY_AUTH_USERS_0_PASSWORD, then _1_ and so on), the rest from application.yaml. A gateway nobody can log in to
// is a mistake, so it doesn't start without a user. No message here repeats a password: Boot prints them when the gateway fails to start.
@ConfigurationProperties("gateway.auth")
public record AuthProperties(List<User> users, Duration accessTokenLifetime, List<String> publicPaths) {

    public AuthProperties {
        if (isNull(users) || users.isEmpty()) {
            throw new IllegalArgumentException("No user is set, so nobody could log in: set GATEWAY_AUTH_USERS_0_USERNAME and GATEWAY_AUTH_USERS_0_PASSWORD");
        }
        final Set<String> usernames = new HashSet<>();
        for (int index = 0; index < users.size(); index++) {
            final User user = users.get(index);
            if (isNull(user.username()) || user.username().isBlank()) {
                throw new IllegalArgumentException("User %d has no username: set GATEWAY_AUTH_USERS_%d_USERNAME".formatted(index, index));
            }
            if (isNull(user.password()) || user.password().isBlank()) {
                throw new IllegalArgumentException("User %s has no password: set GATEWAY_AUTH_USERS_%d_PASSWORD".formatted(user.username(), index));
            }
            if (user.password().getBytes(UTF_8).length > Accounts.MAX_PASSWORD_BYTES) {
                final String message = "User %s has a password longer than %d bytes, more than can be checked: shorten GATEWAY_AUTH_USERS_%d_PASSWORD";
                throw new IllegalArgumentException(message.formatted(user.username(), Accounts.MAX_PASSWORD_BYTES, index));
            }
            if (!usernames.add(user.username())) {
                throw new IllegalArgumentException("User %s is set more than once".formatted(user.username()));
            }
        }
        if (isNull(accessTokenLifetime) || !accessTokenLifetime.isPositive()) {
            throw new IllegalArgumentException("gateway.auth.access-token-lifetime must be longer than 0, but is " + accessTokenLifetime);
        }
        if (isNull(publicPaths)) {
            throw new IllegalArgumentException("gateway.auth.public-paths is missing");
        }
        users = List.copyOf(users);
        publicPaths = List.copyOf(publicPaths);
    }

    // toString leaves the password out, so that nothing that prints a user prints it.
    public record User(String username, String password) {

        @Override
        public String toString() {
            return "User[username=" + username + "]";
        }
    }
}
