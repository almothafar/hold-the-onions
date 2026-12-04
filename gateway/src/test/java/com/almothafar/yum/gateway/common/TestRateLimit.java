package com.almothafar.yum.gateway.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;

// What a client over a rate limit gets back, and the header a test names its client in.
public final class TestRateLimit {

    // Where the UI's nginx names the browser's address, which the gateway takes for the client.
    public static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private TestRateLimit() {
    }

    // A 429 that says, in Retry-After and in its problem details, to wait at least a second and at most mostSeconds, the time one request takes to
    // come back. detailFormat is the problem's detail with %s where those seconds go.
    public static void assertTooManyRequests(RestTestClient.ResponseSpec answer, long mostSeconds, String detailFormat) {
        final var refused = answer.expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        final String retryAfter = refused.returnResult().getResponseHeaders().getFirst(RETRY_AFTER);
        assertThat(retryAfter).isNotNull();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, mostSeconds);
        refused.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON).expectBody().json("""
                {"status": 429, "title": "Too Many Requests", "detail": "%s"}
                """.formatted(detailFormat.formatted(retryAfter)), JsonCompareMode.STRICT);
    }
}
