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

    // The login's id, 16 random bytes, and a secret of 32 more, so nobody guesses one.
    @Test
    void makesEveryTokenRandomAndLong() {
        final Set<String> values = new HashSet<>();
        for (int login = 0; login < 100; login++) {
            values.add(refreshTokens.start("reader").value());
        }

        assertThat(values).hasSize(100).allSatisfy(value -> assertThat(value).matches("[A-Za-z0-9_-]{22}\\.[A-Za-z0-9_-]{43}"));
    }

    @Test
    void refusesATokenItNeverGave() {
        refreshTokens.start("reader");

        assertThat(refreshTokens.swap("not-a-refresh-token")).isEmpty();
        assertThat(refreshTokens.swap("no-such-login.not-a-secret")).isEmpty();
    }

    // A refresh replaces the hash the login keeps, so a client that refreshes in a loop doesn't fill the gateway's memory.
    @Test
    void keepsOneHashPerLoginHoweverOftenItsTokensAreSwapped() {
        RefreshToken token = refreshTokens.start("reader");
        for (int refresh = 0; refresh < 1000; refresh++) {
            token = swapped(token);
        }

        assertThat(refreshTokens.hashesKept()).isOne();
    }

    // Only a copy could be used twice: the login ends, so the token swapped for it first stops working too, whoever holds it.
    @Test
    void endsTheLoginWhenATokenIsUsedTwice() {
        final RefreshToken first = refreshTokens.start("reader");
        final RefreshToken second = swapped(first);

        assertThat(refreshTokens.swap(first.value())).isEmpty();
        assertThat(refreshTokens.swap(second.value())).isEmpty();
    }

    // However many swaps ago it was, an earlier token still names its login.
    @Test
    void endsTheLoginWhenATokenSwappedLongAgoIsUsedAgain() {
        final RefreshToken first = refreshTokens.start("reader");
        RefreshToken latest = first;
        for (int refresh = 0; refresh < 100; refresh++) {
            latest = swapped(latest);
        }

        assertThat(refreshTokens.swap(first.value())).isEmpty();
        assertThat(refreshTokens.swap(latest.value())).isEmpty();
    }

    // Only someone who holds one of the login's tokens knows the id they name.
    @Test
    void endsTheLoginForAnyOtherTokenThatNamesIt() {
        final RefreshToken token = refreshTokens.start("reader");
        final String loginId = token.value().substring(0, token.value().indexOf('.'));

        assertThat(refreshTokens.swap(loginId + ".not-the-secret")).isEmpty();
        assertThat(refreshTokens.swap(token.value())).isEmpty();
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

    // A logout from a tab that holds an earlier token still logs the user out.
    @Test
    void endsTheLoginOnLogoutWithAnEarlierToken() {
        final RefreshToken first = refreshTokens.start("reader");
        final RefreshToken second = swapped(first);

        refreshTokens.end(first.value());

        assertThat(refreshTokens.swap(second.value())).isEmpty();
    }

    @Test
    void forgetsALoginOnceItEnds() {
        final RefreshToken loggedOut = refreshTokens.start("reader");
        final RefreshToken copied = refreshTokens.start("cook");
        swapped(copied);

        refreshTokens.end(loggedOut.value());
        refreshTokens.swap(copied.value());

        assertThat(refreshTokens.hashesKept()).isZero();
    }

    @Test
    void forgetsLoginsThatRanOutWhenTheNextOneStarts() {
        refreshTokens.start("reader");
        letPass(EIGHT_HOURS);

        refreshTokens.start("cook");

        assertThat(refreshTokens.hashesKept()).isOne();
    }

    @Test
    void ignoresALogoutWithATokenItNeverGave() {
        final RefreshToken token = refreshTokens.start("reader");

        refreshTokens.end("not-a-refresh-token");
        refreshTokens.end("no-such-login.not-a-secret");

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
        assertThat(refreshTokens.hashesKept()).isZero();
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
