package com.almothafar.yum.gateway;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.time.Duration;
import java.util.Optional;

// How many requests of a kind each client may make: so many a minute and so many a day. A client is the address a request comes from: the UI's nginx
// sends the browser's in X-Forwarded-For, which the gateway reads in place of its own caller's (server.forward-headers-strategy). Each limit is a Bucket4j
// bandwidth whose tokens come back evenly over its period, so 10 a minute gives one back every 6 seconds, and a client that has waited may make up to
// twice as many in any one minute, or day. The counts live in memory: a restart starts them all again.
public final class ClientRateLimiter {

    // So that many addresses can't fill the memory: past this many clients, Caffeine forgets one it has seen little of.
    private static final long MAX_CLIENTS = 10_000;

    private static final long NANOS_PER_SECOND = Duration.ofSeconds(1).toNanos();

    // What the limits count, in a refusal's words, such as "login attempts".
    private final String requests;

    private final Bandwidth perMinute;

    private final Bandwidth perDay;

    private final TimeMeter clock;

    // A client's bucket is full again at the latest a day after its last request, so forgetting it then loses nothing.
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder().maximumSize(MAX_CLIENTS).expireAfterAccess(Duration.ofDays(1)).build();

    public ClientRateLimiter(String requests, RateLimit limit) {
        this(requests, limit, TimeMeter.SYSTEM_MILLISECONDS);
    }

    ClientRateLimiter(String requests, RateLimit limit, TimeMeter clock) {
        this.requests = requests;
        this.perMinute = Bandwidth.builder().capacity(limit.perMinute()).refillGreedy(limit.perMinute(), Duration.ofMinutes(1)).build();
        this.perDay = Bandwidth.builder().capacity(limit.perDay()).refillGreedy(limit.perDay(), Duration.ofDays(1)).build();
        this.clock = clock;
    }

    // Within both limits, counts the request against its client's and answers empty. Over either, counts nothing and answers why.
    public Optional<Refusal> tryRequest(HttpServletRequest request) {
        return tryRequest(request.getRemoteAddr());
    }

    // The seconds to wait are rounded up, so that a request after them gets through.
    Optional<Refusal> tryRequest(String client) {
        final ConsumptionProbe probe = buckets.get(client, this::newBucket).tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return Optional.empty();
        }
        final long secondsToWait = Math.ceilDiv(probe.getNanosToWaitForRefill(), NANOS_PER_SECOND);
        final String detail = "Too many %s from this client, which may make %d a minute and %d a day; try again in %d %s"
                .formatted(requests, perMinute.getCapacity(), perDay.getCapacity(), secondsToWait, secondsToWait == 1 ? "second" : "seconds");
        return Optional.of(new Refusal(secondsToWait, detail));
    }

    private Bucket newBucket(String client) {
        return Bucket.builder().addLimit(perMinute).addLimit(perDay).withCustomTimePrecision(clock).build();
    }

    // A request over a limit: how many seconds its client must wait, and why, as its 429 answers them, in Retry-After and in problem details.
    public record Refusal(long secondsToWait, String detail) {

        public String retryAfter() {
            return String.valueOf(secondsToWait);
        }

        public ProblemDetail problem() {
            return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, detail);
        }
    }
}
