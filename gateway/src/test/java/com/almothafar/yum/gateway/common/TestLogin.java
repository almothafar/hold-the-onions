package com.almothafar.yum.gateway.common;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;

// Logging in as the user in src/test/resources/config/application.yaml, and keeping the login going, the way the UI does.
public final class TestLogin {

    public static final String USERNAME = "reader";

    public static final String PASSWORD = "test-password";

    public static final String REFRESH_COOKIE = "refresh_token";

    private TestLogin() {
    }

    // The Authorization header a request to a closed path needs, with a fresh access token.
    public static String authorization(RestTestClient client) {
        return "Bearer " + login(client, USERNAME, PASSWORD).expectStatus().isOk().expectBody(Map.class).returnResult().getResponseBody().get("accessToken");
    }

    public static RestTestClient.ResponseSpec login(RestTestClient client, String username, String password) {
        return client.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"username": "%s", "password": "%s"}
                        """.formatted(username, password))
                .exchange();
    }

    // The client keeps no cookies, so each refresh sends the one the test means, as a browser sends the last it was given.
    public static RestTestClient.ResponseSpec refresh(RestTestClient client, String refreshCookie) {
        return client.post().uri("/api/auth/refresh").cookie(REFRESH_COOKIE, refreshCookie).exchange();
    }

    // The refresh cookie a login or a refresh set.
    public static String refreshCookie(EntityExchangeResult<?> answer) {
        return answer.getResponseCookies().getFirst(REFRESH_COOKIE).getValue();
    }
}
