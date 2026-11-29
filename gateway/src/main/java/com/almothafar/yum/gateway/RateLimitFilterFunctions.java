package com.almothafar.yum.gateway;

import io.github.bucket4j.TimeMeter;
import org.springframework.cloud.gateway.server.mvc.filter.SimpleFilterSupplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.util.OptionalLong;

// Filters a route in application.yaml can name, beside the gateway's own. The gateway has a Bucket4j rate limit of its own (RateLimit), but it answers
// a refused request with an empty 429: no Retry-After, and no problem-details body.
public final class RateLimitFilterFunctions {

    private RateLimitFilterFunctions() {
    }

    // RateLimitPerClient: each client may make perMinute requests a minute and perDay a day down the route. A client is the address a request comes from.
    // The UI's nginx sends the browser's in X-Forwarded-For, which the gateway reads in place of its own caller's (server.forward-headers-strategy).
    // A request over a limit goes no further: it gets a 429 with Retry-After in seconds and a problem-details body, as the api's errors have.
    public static HandlerFilterFunction<ServerResponse, ServerResponse> rateLimitPerClient(long perMinute, long perDay) {
        final ClientRateLimiter limiter = new ClientRateLimiter(perMinute, perDay, TimeMeter.SYSTEM_MILLISECONDS);
        return (request, next) -> {
            final OptionalLong secondsToWait = limiter.tryRequest(request.servletRequest().getRemoteAddr());
            return secondsToWait.isEmpty() ? next.handle(request) : tooManyRequests(perMinute, perDay, secondsToWait.getAsLong());
        };
    }

    private static ServerResponse tooManyRequests(long perMinute, long perDay, long secondsToWait) {
        final String detail = "Too many requests from this client, which may make %d a minute and %d a day; try again in %d %s"
                .formatted(perMinute, perDay, secondsToWait, secondsToWait == 1 ? "second" : "seconds");
        return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(secondsToWait))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, detail));
    }

    // Lets the routes find the filters above by name, as the gateway's own suppliers do for its filters.
    @Component
    static class FilterSupplier extends SimpleFilterSupplier {

        FilterSupplier() {
            super(RateLimitFilterFunctions.class);
        }
    }
}
