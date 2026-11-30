package com.almothafar.yum.gateway.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.toUnmodifiableMap;

// The users who may log in, and the check of a login against them. Each password is hashed once, at startup, and only the hash is kept: the passwords
// themselves stay in the environment they came from.
class Users {

    // BCrypt reads no more of a password than this, so a longer one would pass for the password it starts with.
    private static final int MAX_PASSWORD_BYTES = 72;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private final Map<String, String> hashes;

    // What an unknown username's password is checked against, so that it takes as long as a wrong password and the time tells nothing about which
    // usernames exist. No password matches it: it is the hash of a random value nobody knows.
    private final String unknownUserHash = encoder.encode(UUID.randomUUID().toString());

    Users(Settings settings) {
        this.hashes = settings.users().stream().collect(toUnmodifiableMap(Credentials::username, user -> encoder.encode(user.password())));
    }

    // Whether the username is a user's and the password is that user's. Usernames are matched exactly, case included. A password too long to check is
    // wrong, whatever it starts with.
    boolean accept(Credentials login) {
        if (!fitsBCrypt(login.password())) {
            return false;
        }
        final String hash = hashes.get(login.username());
        final boolean matches = encoder.matches(login.password(), isNull(hash) ? unknownUserHash : hash);
        return matches && nonNull(hash);
    }

    private static boolean fitsBCrypt(String password) {
        return password.getBytes(UTF_8).length <= MAX_PASSWORD_BYTES;
    }

    // Who may log in: gateway.auth.users, set through the environment (GATEWAY_AUTH_USERS_0_USERNAME, GATEWAY_AUTH_USERS_0_PASSWORD, then _1_ and so
    // on). A gateway nobody can log in to is a mistake, so it doesn't start without a user. No message here repeats a password: Boot prints them when
    // the gateway fails to start.
    record Settings(List<Credentials> users) {

        Settings {
            if (isNull(users) || users.isEmpty()) {
                final String message = "No user is set, so nobody could log in: set GATEWAY_AUTH_USERS_0_USERNAME and GATEWAY_AUTH_USERS_0_PASSWORD";
                throw new IllegalArgumentException(message);
            }
            final Set<String> usernames = new HashSet<>();
            for (int index = 0; index < users.size(); index++) {
                final Credentials user = users.get(index);
                if (isNull(user.username()) || user.username().isBlank()) {
                    throw new IllegalArgumentException("User %d has no username: set GATEWAY_AUTH_USERS_%d_USERNAME".formatted(index, index));
                }
                if (isNull(user.password()) || user.password().isBlank()) {
                    throw new IllegalArgumentException("User %s has no password: set GATEWAY_AUTH_USERS_%d_PASSWORD".formatted(user.username(), index));
                }
                if (!fitsBCrypt(user.password())) {
                    final String message = "User %s has a password longer than %d bytes, more than can be checked: shorten GATEWAY_AUTH_USERS_%d_PASSWORD";
                    throw new IllegalArgumentException(message.formatted(user.username(), MAX_PASSWORD_BYTES, index));
                }
                if (!usernames.add(user.username())) {
                    throw new IllegalArgumentException("User %s is set more than once".formatted(user.username()));
                }
            }
            users = List.copyOf(users);
        }
    }
}
