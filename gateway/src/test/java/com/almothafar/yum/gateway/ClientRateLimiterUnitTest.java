package com.almothafar.yum.gateway;

import com.almothafar.yum.gateway.ClientRateLimiter.Refusal;

import io.github.bucket4j.TimeMeter;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// 10 requests a minute and 30 a day, on a clock that moves only when a test moves it.
class ClientRateLimiterUnitTest {

    private static final String CLIENT = "203.0.113.7";

    private final AtomicLong nanos = new AtomicLong();

    private final ClientRateLimiter limiter = new ClientRateLimiter("requests", new RateLimit(10, 30), new TimeMeter() {
        @Override
        public long currentTimeNanos() {
            return nanos.get();
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    });

    private void wait(Duration duration) {
        nanos.addAndGet(duration.toNanos());
    }

    private void allowsRequests(int count) {
        IntStream.range(0, count).forEach(request -> assertThat(limiter.tryRequest(CLIENT)).as("request %d", request + 1).isEmpty());
    }

    @Test
    void refusesTheEleventhRequestInAMinuteUntilOneOfTheTenComesBack() {
        allowsRequests(10);

        assertThat(limiter.tryRequest(CLIENT)).map(Refusal::secondsToWait).hasValue(6L);
        wait(Duration.ofSeconds(6));
        assertThat(limiter.tryRequest(CLIENT)).isEmpty();
        assertThat(limiter.tryRequest(CLIENT)).map(Refusal::secondsToWait).hasValue(6L);
    }

    @Test
    void namesTheRequestsTheLimitsAndTheWaitInARefusal() {
        allowsRequests(10);

        final Refusal refusal = limiter.tryRequest(CLIENT).orElseThrow();

        assertThat(refusal.detail()).isEqualTo("Too many requests from this client, which may make 10 a minute and 30 a day; try again in 6 seconds");
        assertThat(refusal.retryAfter()).isEqualTo("6");
        assertThat(refusal.problem().getStatus()).isEqualTo(429);
        assertThat(refusal.problem().getDetail()).isEqualTo(refusal.detail());
    }

    // A request after the seconds it was told to wait gets through, so they are never fewer than it takes, and never 0.
    @Test
    void roundsTheWaitUpToWholeSeconds() {
        allowsRequests(10);
        wait(Duration.ofMillis(5_500));

        final Refusal refusal = limiter.tryRequest(CLIENT).orElseThrow();

        assertThat(refusal.secondsToWait()).isEqualTo(1);
        assertThat(refusal.detail()).endsWith("try again in 1 second");
    }

    // One request every 6 seconds stays within the minute's limit; the 31st of the day is refused until the first of them comes back, 48 minutes
    // after it went.
    @Test
    void refusesTheThirtyFirstRequestInADay() {
        for (int request = 0; request < 30; request++) {
            assertThat(limiter.tryRequest(CLIENT)).as("request %d", request + 1).isEmpty();
            wait(Duration.ofSeconds(6));
        }

        assertThat(limiter.tryRequest(CLIENT)).map(Refusal::secondsToWait).hasValue(Duration.ofMinutes(48).minusSeconds(6 * 30).toSeconds());
        wait(Duration.ofMinutes(48).minusSeconds(6 * 30));
        assertThat(limiter.tryRequest(CLIENT)).isEmpty();
    }

    // Asking again and again while refused costs nothing: the day still has its 20 other requests.
    @Test
    void doesNotCountARefusedRequest() {
        allowsRequests(10);
        IntStream.range(0, 50).forEach(request -> assertThat(limiter.tryRequest(CLIENT)).isPresent());

        for (int request = 0; request < 20; request++) {
            wait(Duration.ofSeconds(6));
            assertThat(limiter.tryRequest(CLIENT)).as("request %d", request + 11).isEmpty();
        }
    }

    @Test
    void countsEachClientOnItsOwn() {
        allowsRequests(10);

        assertThat(limiter.tryRequest("198.51.100.4")).isEmpty();
        assertThat(limiter.tryRequest(CLIENT)).isPresent();
    }
}
