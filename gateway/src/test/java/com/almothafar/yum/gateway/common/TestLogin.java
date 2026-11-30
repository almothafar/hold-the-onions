package com.almothafar.yum.gateway.common;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;

// Logging in as the user in src/test/resources/config/application.yaml, the way the UI does.
public final class TestLogin {

    public static final String USERNAME = "reader";

    public static final String PASSWORD = "test-password";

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
}
