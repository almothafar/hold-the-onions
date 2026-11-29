package com.almothafar.yum.gateway.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;

import static com.almothafar.yum.gateway.common.TestLogin.PASSWORD;
import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;
import static com.almothafar.yum.gateway.common.TestLogin.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;

// POST /api/auth/login, against the user in src/test/resources/config/application.yaml.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class LoginIntegrationTest {

    private static final ParameterizedTypeReference<Map<String, Object>> ANSWER = new ParameterizedTypeReference<>() {
    };

    private static final String WRONG_CREDENTIALS = """
            {"status": 401, "title": "Unauthorized", "detail": "Wrong username or password"}
            """;

    private static final String MISSING_CREDENTIALS = """
            {"status": 400, "title": "Bad Request", "detail": "A login needs a username and a password"}
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private JwtDecoder decoder;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    @Test
    void answersAnAccessTokenNamingTheUserForFifteenMinutes() {
        final Map<String, Object> answer = login(client, USERNAME, PASSWORD).expectStatus().isOk().expectBody(ANSWER).returnResult().getResponseBody();

        assertThat(answer).containsOnlyKeys("accessToken", "expiresIn").containsEntry("expiresIn", 900);
        final Jwt token = decoder.decode((String) answer.get("accessToken"));
        assertThat(token.getSubject()).isEqualTo(USERNAME);
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    // RFC 6749 asks this of any answer that carries a token.
    @Test
    void asksThatTheAnswerIsNotStored() {
        login(client, USERNAME, PASSWORD).expectStatus().isOk().expectHeader().value(CACHE_CONTROL, value -> assertThat(value).contains("no-store"));
    }

    // The same answer for each, so that it tells nothing about which usernames exist.
    static Stream<Arguments> wrongCredentials() {
        return Stream.of(
                arguments(USERNAME, "wrong-password"),
                arguments("nobody", PASSWORD),
                arguments("Reader", PASSWORD),
                arguments(USERNAME, PASSWORD.toUpperCase()),
                arguments(USERNAME, "x".repeat(100)));
    }

    @ParameterizedTest
    @MethodSource("wrongCredentials")
    void refusesWrongCredentialsWithProblemDetails(String username, String password) {
        login(client, username, password)
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .json(WRONG_CREDENTIALS, JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "{\"username\": \"reader\"}", "{\"password\": \"test-password\"}", "{\"username\": \" \", \"password\": \"test-password\"}",
            "{\"username\": \"reader\", \"password\": \"\"}", "{\"username\": null, \"password\": null}"})
    void refusesALoginWithoutAUsernameOrPassword(String body) {
        client.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .json(MISSING_CREDENTIALS, JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json", "[\"reader\", \"test-password\"]"})
    void refusesABodyThatIsNotCredentials(String body) {
        client.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
