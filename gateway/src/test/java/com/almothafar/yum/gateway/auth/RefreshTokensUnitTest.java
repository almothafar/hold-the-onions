package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.RefreshTokens.RefreshToken;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

// Against a clock the test moves, so that a login can run out without waiting for it.
class RefreshTokensUnitTest {

    private static final Duration EIGHT_HOURS = Duration.ofHours(8);

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-11-30T09:00:00Z"));

    private final InstantSource clock = now::get;

    private final RefreshTokens refreshTokens = new RefreshTokens(EIGHT_HOURS, clock);

    private void letPass(Duration time) {
        now.updateAndGet(instant -> instant.plus(time));
    }

    private RefreshToken swapped(RefreshToken token) {
        return refreshTokens.swap(token.value()).orElseThrow();
    }

    @Test
    void swapsATokenForTheLoginsNextOne() {
        final RefreshToken first = refreshTokens.start("reader");

        final RefreshToken second = swapped(first);
        final RefreshToken third = swapped(second);

        assertThat(second.username()).isEqualTo("reader");
        assertThat(third.username()).isEqualTo("reader");
        assertThat(Set.of(first.value(), second.value(), third.value())).hasSize(3);
    }

    // 32 random bytes, so nobody guesses one.
    @Test
    void makesEveryTokenRandomAndLong() {
        final Set<String> values = new HashSet<>();
        for (int login = 0; login < 100; login++) {
            values.add(refreshTokens.start("reader").value());
        }

        assertThat(values).hasSize(100).allSatisfy(value -> assertThat(value).matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    void refusesATokenItNeverGave() {
        refreshTokens.start("reader");

        assertThat(refreshTokens.swap("not-a-refresh-token")).isEmpty();
    }

    // Only a copy could be used twice: the login ends, so the token swapped for it first stops working too, whoever holds it.
    @Test
    void endsTheLoginWhenATokenIsUsedTwice() {
        final RefreshToken first = refreshTokens.start("reader");
        final RefreshToken second = swapped(first);

        assertThat(refreshTokens.swap(first.value())).isEmpty();
        assertThat(refreshTokens.swap(second.value())).isEmpty();
    }

    @Test
    void endsOnlyTheLoginWhoseTokenWasUsedTwice() {
        final RefreshToken reader = refreshTokens.start("reader");
        final RefreshToken cook = refreshTokens.start("cook");
        swapped(reader);

        assertThat(refreshTokens.swap(reader.value())).isEmpty();
        assertThat(swapped(cook).username()).isEqualTo("cook");
    }

    @Test
    void endsTheLoginOnLogout() {
        final RefreshToken first = refreshTokens.start("reader");
        final RefreshToken second = swapped(first);

        refreshTokens.end(second.value());

        assertThat(refreshTokens.swap(second.value())).isEmpty();
    }

    @Test
    void ignoresALogoutWithATokenItNeverGave() {
        final RefreshToken token = refreshTokens.start("reader");

        refreshTokens.end("not-a-refresh-token");

        assertThat(refreshTokens.swap(token.value())).isPresent();
    }

    // However often its tokens are swapped, a login ends when it reaches the login lifetime.
    @Test
    void stopsSwappingWhenTheLoginRunsOut() {
        RefreshToken token = refreshTokens.start("reader");
        for (int hour = 1; hour < 8; hour++) {
            letPass(Duration.ofHours(1));
            token = swapped(token);
        }
        letPass(Duration.ofMinutes(59));
        final RefreshToken last = swapped(token);

        letPass(Duration.ofMinutes(1));

        assertThat(refreshTokens.swap(last.value())).isEmpty();
    }

    // What the cookie's Max-Age is made of.
    @Test
    void saysHowLongTheLoginMayStillGoOn() {
        final RefreshToken first = refreshTokens.start("reader");
        letPass(Duration.ofHours(3));

        final RefreshToken second = swapped(first);

        assertThat(first.lifetime()).isEqualTo(EIGHT_HOURS);
        assertThat(second.lifetime()).isEqualTo(Duration.ofHours(5));
    }

    @Test
    void printsATokenWithoutItsValue() {
        final RefreshToken token = refreshTokens.start("reader");

        assertThat(token.toString()).contains("reader").doesNotContain(token.value());
    }
}
