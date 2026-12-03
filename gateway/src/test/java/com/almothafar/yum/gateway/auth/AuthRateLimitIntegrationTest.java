package com.almothafar.yum.gateway.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import static com.almothafar.yum.gateway.common.TestLogin.PASSWORD;
import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;
import static com.almothafar.yum.gateway.common.TestLogin.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;
import static org.springframework.http.HttpHeaders.SET_COOKIE;

// The shipped limits on logins, 5 a minute and 30 a day per client, and on refreshes, 10 a minute and 500 a day. The other tests all log in from one
// address, under the higher limits of config/application.yaml, so this one reads only the shipped application.yaml and sets its user itself. Every test
// is a client of its own, named by the address in X-Forwarded-For, since the counts last as long as the gateway does.
@SpringBootTest(
        webEnvironment = RANDOM_PORT,
        properties = {
                "spring.config.location=classpath:/application.yaml",
                "gateway.auth.users[0].username=" + USERNAME,
                "gateway.auth.users[0].password=" + PASSWORD})
class AuthRateLimitIntegrationTest {

    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private static final String COOKIE = "refresh_token";

    private static final String WRONG_PASSWORD = "test-password-wrong";

    @LocalServerPort
    private int port;

    private RestTestClient from(String clientAddress) {
        return RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).defaultHeader(X_FORWARDED_FOR, clientAddress).build();
    }

    private static String loggedIn(RestTestClient client) {
        return refreshCookie(login(client, USERNAME, PASSWORD).expectStatus().isOk().expectBody().returnResult());
    }

    private static RestTestClient.ResponseSpec refresh(RestTestClient client, String refreshCookie) {
        return client.post().uri("/api/auth/refresh").cookie(COOKIE, refreshCookie).exchange();
    }

    private static String refreshCookie(EntityExchangeResult<?> answer) {
        return answer.getResponseCookies().getFirst(COOKIE).getValue();
    }

    private static void wrongLogins(RestTestClient client, int attempts) {
        for (int attempt = 0; attempt < attempts; attempt++) {
            login(client, USERNAME, WRONG_PASSWORD).expectStatus().isUnauthorized();
        }
    }

    // Answers the refresh cookie the last of them set.
    private static String useUpTheMinutesRefreshes(RestTestClient client, String refreshCookie) {
        String latest = refreshCookie;
        for (int request = 0; request < 10; request++) {
            latest = refreshCookie(refresh(client, latest).expectStatus().isOk().expectBody().returnResult());
        }
        return latest;
    }

    // A 429 that says, in Retry-After and in its problem details, to wait no longer than it takes one request to come back, and sets no cookie.
    private static void refusedForSeconds(RestTestClient.ResponseSpec answer, long atMost, String detail) {
        final var refused = answer.expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS).expectHeader().doesNotExist(SET_COOKIE);
        final String retryAfter = refused.returnResult().getResponseHeaders().getFirst(RETRY_AFTER);
        assertThat(retryAfter).isNotNull();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, atMost);
        refused.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON).expectBody().json("""
                {"status": 429, "title": "Too Many Requests", "detail": "%s"}
                """.formatted(detail.formatted(retryAfter)), JsonCompareMode.STRICT);
    }

    // Wrong passwords count, and the sixth attempt is refused before its password is checked, the right one included.
    @Test
    void refusesTheSixthLoginAttemptInAMinute() {
        final RestTestClient client = from("203.0.113.21");
        wrongLogins(client, 5);

        refusedForSeconds(login(client, USERNAME, PASSWORD), 12,
                "Too many login attempts from this client, which may make 5 a minute and 30 a day; try again in %s seconds");
    }

    @Test
    void letsAnotherClientLogInWhileOneIsRefused() {
        final RestTestClient refusedClient = from("203.0.113.22");
        wrongLogins(refusedClient, 5);
        login(refusedClient, USERNAME, PASSWORD).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        login(from("198.51.100.22"), USERNAME, PASSWORD).expectStatus().isOk();
    }

    // The refused refresh neither swaps nor ends its login: the browser keeps its cookie, which still works, here from another address.
    @Test
    void refusesTheEleventhRefreshInAMinuteAndKeepsItsLogin() {
        final RestTestClient client = from("203.0.113.23");
        final String refreshCookie = useUpTheMinutesRefreshes(client, loggedIn(client));

        refusedForSeconds(refresh(client, refreshCookie), 6,
                "Too many refreshes from this client, which may make 10 a minute and 500 a day; try again in %s seconds");

        refresh(from("198.51.100.23"), refreshCookie).expectStatus().isOk();
    }

    @Test
    void stillRefreshesForAClientRefusedLogins() {
        final RestTestClient client = from("203.0.113.24");
        final String refreshCookie = loggedIn(client);
        // The login was the first of the minute's five attempts.
        wrongLogins(client, 4);
        login(client, USERNAME, PASSWORD).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        refresh(client, refreshCookie).expectStatus().isOk();
    }

    @Test
    void stillLogsInAClientRefusedRefreshes() {
        final RestTestClient client = from("203.0.113.25");
        final String refreshCookie = useUpTheMinutesRefreshes(client, loggedIn(client));
        refresh(client, refreshCookie).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        login(client, USERNAME, PASSWORD).expectStatus().isOk();
    }
}
