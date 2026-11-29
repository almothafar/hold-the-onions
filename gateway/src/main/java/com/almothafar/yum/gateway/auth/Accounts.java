package com.almothafar.yum.gateway.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.toUnmodifiableMap;

// The users in gateway.auth.users, and the check of a username and password against them. Each password is hashed once, at startup, and only the
// hash is kept.
@Component
class Accounts {

    // BCrypt reads no more of a password than this, so a longer one would pass for the password it starts with. AuthProperties keeps users'
    // passwords within it.
    static final int MAX_PASSWORD_BYTES = 72;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private final Map<String, String> hashes;

    // What an unknown username's password is checked against, so that it takes as long as a wrong password and the time tells nothing about which
    // usernames exist. No password matches it: it is the hash of a random value nobody knows.
    private final String unknownUserHash = encoder.encode(UUID.randomUUID().toString());

    Accounts(AuthProperties auth) {
        this.hashes = auth.users().stream().collect(toUnmodifiableMap(AuthProperties.User::username, user -> encoder.encode(user.password())));
    }

    // Whether the username is a user's and the password is that user's. Usernames are matched exactly, case included. A password longer than any
    // user's is wrong, whatever it starts with.
    boolean accept(String username, String password) {
        if (password.getBytes(UTF_8).length > MAX_PASSWORD_BYTES) {
            return false;
        }
        final String hash = hashes.get(username);
        final boolean matches = encoder.matches(password, isNull(hash) ? unknownUserHash : hash);
        return matches && nonNull(hash);
    }
}
