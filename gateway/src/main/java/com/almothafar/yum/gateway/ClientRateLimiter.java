package com.almothafar.yum.gateway;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;

import java.time.Duration;
import java.util.OptionalLong;

// How many requests each client may make: so many a minute and so many a day. Each limit is a Bucket4j bandwidth whose tokens come back evenly over its
// period, so 10 a minute gives one back every 6 seconds. The counts live in memory: a restart starts them all again.
public final class ClientRateLimiter {

    // So that many addresses can't fill the memory: past this many clients, Caffeine forgets one it has seen little of.
    private static final long MAX_CLIENTS = 10_000;

    private static final long NANOS_PER_SECOND = Duration.ofSeconds(1).toNanos();

    private final Bandwidth perMinute;

    private final Bandwidth perDay;

    private final TimeMeter clock;

    // A client's bucket is full again at the latest a day after its last request, so forgetting it then loses nothing.
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder().maximumSize(MAX_CLIENTS).expireAfterAccess(Duration.ofDays(1)).build();

    public ClientRateLimiter(long perMinute, long perDay) {
        this(perMinute, perDay, TimeMeter.SYSTEM_MILLISECONDS);
    }

    ClientRateLimiter(long perMinute, long perDay, TimeMeter clock) {
        this.perMinute = Bandwidth.builder().capacity(perMinute).refillGreedy(perMinute, Duration.ofMinutes(1)).build();
        this.perDay = Bandwidth.builder().capacity(perDay).refillGreedy(perDay, Duration.ofDays(1)).build();
        this.clock = clock;
    }

    // Within both limits, counts the client's request and answers empty. Over either, counts nothing and answers how many seconds the client must wait,
    // rounded up so that a request after them gets through.
    public OptionalLong tryRequest(String client) {
        final ConsumptionProbe probe = buckets.get(client, this::newBucket).tryConsumeAndReturnRemaining(1);
        return probe.isConsumed() ? OptionalLong.empty() : OptionalLong.of(Math.ceilDiv(probe.getNanosToWaitForRefill(), NANOS_PER_SECOND));
    }

    // Why a request over a limit is refused, in a problem's words: "Too many login attempts from this client, which may make 5 a minute and 30 a day;
    // try again in 12 seconds", where the caller names the requests.
    public String refusal(String requests, long secondsToWait) {
        return "Too many %s from this client, which may make %d a minute and %d a day; try again in %d %s"
                .formatted(requests, perMinute.getCapacity(), perDay.getCapacity(), secondsToWait, secondsToWait == 1 ? "second" : "seconds");
    }

    private Bucket newBucket(String client) {
        return Bucket.builder().addLimit(perMinute).addLimit(perDay).withCustomTimePrecision(clock).build();
    }
}
