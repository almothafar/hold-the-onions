package com.almothafar.yum.gateway.auth;

import lombok.extern.slf4j.Slf4j;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

// The refresh tokens that keep logins going without the password. Each is a random value, swapped once for an access token and the login's next
// refresh token. A login's refresh tokens stop working gateway.auth.login-lifetime after it started, however often they are swapped, and all of them
// stop once one is used a second time, since only a copy could be. Kept in memory, like the signing key, so a restart ends every login, and only as
// hashes, so that nothing in memory is a refresh token itself.
@Slf4j
class RefreshTokens {

    private static final Base64.Encoder BASE64URL = Base64.getUrlEncoder().withoutPadding();

    private static final int TOKEN_BYTES = 32;

    private final Duration loginLifetime;

    private final InstantSource clock;

    private final SecureRandom random = new SecureRandom();

    // Every refresh token a login was given, swapped or not, by its hash: a swapped one used again ends its login.
    private final Map<String, Issued> issued = new ConcurrentHashMap<>();

    RefreshTokens(Duration loginLifetime, InstantSource clock) {
        this.loginLifetime = loginLifetime;
        this.clock = clock;
    }

    // A new login's first refresh token. Logins that are over are forgotten here, so that they don't pile up.
    RefreshToken start(String username) {
        final Instant now = clock.instant();
        issued.values().removeIf(token -> token.login().isOverAt(now));
        return issue(new Login(username, now.plus(loginLifetime)), now);
    }

    // The login's next refresh token, for one it was given and hasn't swapped yet. Empty for a token that is unknown, or whose login has ended or run
    // out; a token swapped already ends its login, so that the next one, whoever holds it, stops working too.
    Optional<RefreshToken> swap(String value) {
        final Instant now = clock.instant();
        final Issued token = issued.get(hash(value));
        if (isNull(token) || token.login().isOverAt(now)) {
            return Optional.empty();
        }
        if (!token.swapped().compareAndSet(false, true)) {
            token.login().end();
            log.warn("A refresh token of {} was used a second time, so their login has ended", token.login().username());
            return Optional.empty();
        }
        return Optional.of(issue(token.login(), now));
    }

    // Logging out: the login that the token belongs to ends.
    void end(String value) {
        final Issued token = issued.get(hash(value));
        if (nonNull(token)) {
            token.login().end();
        }
    }

    private RefreshToken issue(Login login, Instant now) {
        final byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        final String value = BASE64URL.encodeToString(bytes);
        issued.put(hash(value), new Issued(login, new AtomicBoolean()));
        return new RefreshToken(value, login.username(), Duration.between(now, login.endsAt()));
    }

    private static String hash(String value) {
        try {
            return BASE64URL.encodeToString(MessageDigest.getInstance("SHA-256").digest(value.getBytes(US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Every Java runtime has SHA-256", ex);
        }
    }

    // A refresh token as the cookie carries it, whose login it belongs to, and how much longer that login may go on. toString leaves the value out.
    record RefreshToken(String value, String username, Duration lifetime) {

        @Override
        public String toString() {
            return "RefreshToken[username=" + username + ", lifetime=" + lifetime + "]";
        }
    }

    private record Issued(Login login, AtomicBoolean swapped) {
    }

    // Who logged in and until when. A login ends early when its user logs out, or when one of its refresh tokens is used a second time.
    private static final class Login {

        private final String username;

        private final Instant endsAt;

        private volatile boolean ended;

        private Login(String username, Instant endsAt) {
            this.username = username;
            this.endsAt = endsAt;
        }

        private String username() {
            return username;
        }

        private Instant endsAt() {
            return endsAt;
        }

        private boolean isOverAt(Instant now) {
            return ended || !now.isBefore(endsAt);
        }

        private void end() {
            ended = true;
        }
    }
}
