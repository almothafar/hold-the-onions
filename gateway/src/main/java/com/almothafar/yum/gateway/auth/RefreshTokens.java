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
import java.util.concurrent.atomic.AtomicReference;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

// The refresh tokens that keep logins going without the password. Each names its login and adds a random secret, and is swapped once for an access
// token and the login's next refresh token. A login's refresh tokens stop working gateway.auth.login-lifetime after it started, however often they are
// swapped, and all of them stop once one is used a second time, since only a copy could be. A login keeps the hash of its latest token only, so that a
// refresh adds nothing to what is kept: any other token that names the login was swapped already. Kept in memory, like the signing key, so a restart
// ends every login, and only as hashes, so that nothing in memory is a refresh token itself.
@Slf4j
class RefreshTokens {

    private static final Base64.Encoder BASE64URL = Base64.getUrlEncoder().withoutPadding();

    private static final int LOGIN_ID_BYTES = 16;

    private static final int SECRET_BYTES = 32;

    private final Duration loginLifetime;

    private final InstantSource clock;

    private final SecureRandom random = new SecureRandom();

    // The logins not known to be over yet, by the id their tokens name.
    private final Map<String, Login> logins = new ConcurrentHashMap<>();

    RefreshTokens(Duration loginLifetime, InstantSource clock) {
        this.loginLifetime = loginLifetime;
        this.clock = clock;
    }

    // A new login's first refresh token. Logins that ran out are forgotten here, so that they don't pile up.
    RefreshToken start(String username) {
        final Instant now = clock.instant();
        logins.values().removeIf(login -> login.isOverAt(now));
        final String id = randomText(LOGIN_ID_BYTES);
        final String value = newValue(id);
        final Login login = new Login(username, now.plus(loginLifetime), new AtomicReference<>(hash(value)));
        logins.put(id, login);
        return new RefreshToken(value, username, Duration.between(now, login.endsAt()));
    }

    // The login's next refresh token, for its latest one. Empty for a token that names no login, or whose login has ended or run out. Any other token
    // that names the login was swapped already, so it ends the login, and the latest one stops working too, whoever holds it. Of two refreshes with the
    // same token at once, one gets the next token and the other ends the login; a logout at the same time comes before the swap, which it then refuses,
    // or after it, as a later logout would.
    Optional<RefreshToken> swap(String value) {
        final Instant now = clock.instant();
        final String id = loginIdOf(value);
        final Login login = isNull(id) ? null : logins.get(id);
        if (isNull(login)) {
            return Optional.empty();
        }
        if (login.isOverAt(now)) {
            logins.remove(id, login);
            return Optional.empty();
        }
        final String next = newValue(id);
        if (login.swap(hash(value), hash(next))) {
            return Optional.of(new RefreshToken(next, login.username(), Duration.between(now, login.endsAt())));
        }
        if (login.end()) {
            log.warn("A refresh token of {} was used a second time, so their login has ended", login.username());
        }
        logins.remove(id, login);
        return Optional.empty();
    }

    // Logging out: the login that the token names ends, whichever of its tokens it is.
    void end(String value) {
        final String id = loginIdOf(value);
        final Login login = isNull(id) ? null : logins.remove(id);
        if (nonNull(login)) {
            login.end();
        }
    }

    // How many refresh-token hashes are kept: one for each login not known to be over yet.
    int hashesKept() {
        return logins.size();
    }

    // The id that a token names its login by: the part before the dot. Null for a value that isn't one of these tokens.
    private static String loginIdOf(String value) {
        final int dot = value.indexOf('.');
        return dot > 0 ? value.substring(0, dot) : null;
    }

    private String newValue(String loginId) {
        return loginId + "." + randomText(SECRET_BYTES);
    }

    private String randomText(int length) {
        final byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return BASE64URL.encodeToString(bytes);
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

    // Who logged in, until when, and the hash of their latest refresh token. The hash goes once the login ends early: when its user logs out, or when
    // one of its refresh tokens is used a second time. Swapping and ending both change the one reference, so neither can come in the middle of the other.
    private record Login(String username, Instant endsAt, AtomicReference<String> latest) {

        private boolean isOverAt(Instant now) {
            return isNull(latest.get()) || !now.isBefore(endsAt);
        }

        // Whether the hash was the latest one, now replaced by the next one's. False once the login has ended.
        private boolean swap(String hash, String next) {
            final String current = latest.get();
            return nonNull(current) && current.equals(hash) && latest.compareAndSet(current, next);
        }

        // Whether the login was still going.
        private boolean end() {
            return nonNull(latest.getAndSet(null));
        }
    }
}
