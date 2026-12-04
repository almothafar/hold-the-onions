package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.common.TestTokens;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Duration;
import java.util.Map;

import static com.almothafar.yum.gateway.common.TestLogin.PASSWORD;
import static com.almothafar.yum.gateway.common.TestLogin.REFRESH_COOKIE;
import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;
import static com.almothafar.yum.gateway.common.TestLogin.login;
import static com.almothafar.yum.gateway.common.TestLogin.refresh;
import static com.almothafar.yum.gateway.common.TestLogin.refreshCookie;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.http.HttpHeaders.SET_COOKIE;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;

// The refresh cookie a login sets, POST /api/auth/refresh and POST /api/auth/logout. The client keeps no cookies, so each request sends the one the test
// means, as a browser sends the last it was given. RefreshTokensUnitTest has a login running out.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class RefreshIntegrationTest {

    private static final String LOGIN_ENDED = """
            {"status": 401, "title": "Unauthorized", "detail": "The login has ended: log in again"}
            """;

    private static final ParameterizedTypeReference<Map<String, Object>> ANSWER = new ParameterizedTypeReference<>() {
    };

    @LocalServerPort
    private int port;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private JwtEncoder gatewayEncoder;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    private String loggedIn() {
        return refreshCookie(login(client, USERNAME, PASSWORD).expectStatus().isOk().expectBody(ANSWER).returnResult());
    }

    private EntityExchangeResult<Map<String, Object>> refreshed(String refreshCookie) {
        return refresh(client, refreshCookie).expectStatus().isOk().expectBody(ANSWER).returnResult();
    }

    // Sent back only to /api/auth, never to scripts, never with a request another site starts, and only over HTTPS; kept as long as the login may go on.
    @Test
    void loginSetsARefreshCookie() {
        login(client, USERNAME, PASSWORD)
                .expectStatus()
                .isOk()
                .expectCookie()
                .value(REFRESH_COOKIE, value -> assertThat(value).matches("[A-Za-z0-9_-]{22}\\.[A-Za-z0-9_-]{43}"))
                .expectCookie()
                .path(REFRESH_COOKIE, "/api/auth")
                .expectCookie()
                .httpOnly(REFRESH_COOKIE, true)
                .expectCookie()
                .sameSite(REFRESH_COOKIE, "Strict")
                .expectCookie()
                .secure(REFRESH_COOKIE, true)
                .expectCookie()
                .maxAge(REFRESH_COOKIE, Duration.ofHours(8));
    }

    @Test
    void refreshSwapsTheCookieForANewAccessTokenAndTheNextCookie() {
        final String first = loggedIn();

        final EntityExchangeResult<Map<String, Object>> refreshed = refreshed(first);

        final Map<String, Object> answer = refreshed.getResponseBody();
        assertThat(answer).containsOnlyKeys("accessToken", "expiresIn").containsEntry("expiresIn", 900);
        assertThat(decoder.decode((String) answer.get("accessToken")).getSubject()).isEqualTo(USERNAME);
        final String second = refreshCookie(refreshed);
        assertThat(second).isNotEqualTo(first);
        refresh(client, second).expectStatus().isOk();
    }

    // A path no route serves lets the new token in, and answers 404.
    @Test
    void theNewAccessTokenOpensClosedPaths() {
        final String accessToken = (String) refreshed(loggedIn()).getResponseBody().get("accessToken");

        client.get().uri("/api/nothing-here").header(AUTHORIZATION, "Bearer " + accessToken).exchange().expectStatus().isNotFound();
    }

    // Only a copy could be used twice, so the login ends: the refusal has the browser forget the cookie, and the cookie swapped for it stops working too.
    @Test
    void aRefreshCookieUsedTwiceEndsTheLogin() {
        final String first = loggedIn();
        final String second = refreshCookie(refreshed(first));

        refresh(client, first)
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentType(APPLICATION_PROBLEM_JSON)
                .expectCookie()
                .maxAge(REFRESH_COOKIE, Duration.ZERO)
                .expectBody()
                .json(LOGIN_ENDED, JsonCompareMode.STRICT);
        refresh(client, second).expectStatus().isUnauthorized().expectBody().json(LOGIN_ENDED, JsonCompareMode.STRICT);
    }

    // Nothing for the browser to forget: clearing the cookie could clear one that a login in another tab set meanwhile.
    @Test
    void refusesARefreshWithoutACookieAndLeavesTheCookiesAlone() {
        client.post()
                .uri("/api/auth/refresh")
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .doesNotExist(SET_COOKIE)
                .expectBody()
                .json(LOGIN_ENDED, JsonCompareMode.STRICT);
    }

    @Test
    void refusesARefreshCookieItNeverGaveAndHasTheBrowserForgetIt() {
        refresh(client, "not-a-refresh-token")
                .expectStatus()
                .isUnauthorized()
                .expectCookie()
                .maxAge(REFRESH_COOKIE, Duration.ZERO)
                .expectBody()
                .json(LOGIN_ENDED, JsonCompareMode.STRICT);
    }

    @Test
    void logoutEndsTheLoginAndHasTheBrowserForgetTheCookie() {
        final String cookie = loggedIn();

        client.post()
                .uri("/api/auth/logout")
                .cookie(REFRESH_COOKIE, cookie)
                .exchange()
                .expectStatus()
                .isNoContent()
                .expectCookie()
                .maxAge(REFRESH_COOKIE, Duration.ZERO)
                .expectCookie()
                .path(REFRESH_COOKIE, "/api/auth");

        refresh(client, cookie).expectStatus().isUnauthorized();
    }

    @Test
    void logsOutWithoutACookieToo() {
        client.post().uri("/api/auth/logout").exchange().expectStatus().isNoContent().expectCookie().maxAge(REFRESH_COOKIE, Duration.ZERO);
    }

    // The UI refreshes because its access token has expired, and may still send it: a public path doesn't read it.
    @Test
    void refreshesWhileStillSendingAnExpiredAccessToken() {
        client.post()
                .uri("/api/auth/refresh")
                .cookie(REFRESH_COOKIE, loggedIn())
                .header(AUTHORIZATION, "Bearer " + TestTokens.expired(gatewayEncoder))
                .exchange()
                .expectStatus()
                .isOk();
    }

    // RFC 6749 asks this of any answer that carries a token.
    @Test
    void asksThatARefreshIsNotStored() {
        refresh(client, loggedIn()).expectStatus().isOk().expectHeader().value(CACHE_CONTROL, value -> assertThat(value).contains("no-store"));
    }
}
