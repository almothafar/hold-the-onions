package com.almothafar.yum.gateway;

import com.almothafar.yum.gateway.ClientRateLimiter.Refusal;

import org.springframework.cloud.gateway.server.mvc.filter.SimpleFilterSupplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.util.Optional;

// Filters a route in application.yaml can name, beside the gateway's own. The gateway has a Bucket4j rate limit of its own (RateLimit), but it answers
// a refused request with an empty 429: no Retry-After, and no problem-details body.
public final class RateLimitFilterFunctions {

    private RateLimitFilterFunctions() {
    }

    // RateLimitPerClient: each client, as ClientRateLimiter tells them apart, may make perMinute requests a minute and perDay a day down the route.
    // A request over a limit goes no further: it gets a 429 with Retry-After in seconds and a problem-details body, as the api's errors have.
    public static HandlerFilterFunction<ServerResponse, ServerResponse> rateLimitPerClient(long perMinute, long perDay) {
        final ClientRateLimiter limiter = new ClientRateLimiter("requests", new RateLimit(perMinute, perDay));
        return (request, next) -> {
            final Optional<Refusal> refusal = limiter.tryRequest(request.servletRequest());
            return refusal.isEmpty() ? next.handle(request) : tooManyRequests(refusal.get());
        };
    }

    private static ServerResponse tooManyRequests(Refusal refusal) {
        return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, refusal.retryAfter())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(refusal.problem());
    }

    // Lets the routes find the filters above by name, as the gateway's own suppliers do for its filters.
    @Component
    static class FilterSupplier extends SimpleFilterSupplier {

        FilterSupplier() {
            super(RateLimitFilterFunctions.class);
        }
    }
}
