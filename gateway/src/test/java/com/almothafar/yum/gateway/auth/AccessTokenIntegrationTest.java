package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.common.TestTokens;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.stream.Stream;

import static com.almothafar.yum.gateway.common.TestLogin.PASSWORD;
import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;
import static com.almothafar.yum.gateway.common.TestLogin.authorization;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;

// Which access tokens the gateway accepts, and what it answers without one. A closed path no route serves shows it without an api behind the gateway:
// a request the gateway lets in gets the 404 of a path nobody serves, and one it refuses gets a 401. GatewayRoutesIntegrationTest has that a refused
// request never reaches the api.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class AccessTokenIntegrationTest {

    private static final String CLOSED_PATH = "/api/nothing-here";

    private static final String NO_TOKEN = """
            {"status": 401, "title": "Unauthorized", "detail": "Log in first: this path needs an access token"}
            """;

    private static final String BAD_TOKEN = """
            {"status": 401, "title": "Unauthorized", "detail": "The access token is not valid, or has expired: log in again"}
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private JwtEncoder gatewayEncoder;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    private RestTestClient.ResponseSpec closedPath(String authorization) {
        return client.get().uri(CLOSED_PATH).header(AUTHORIZATION, authorization).exchange();
    }

    @Test
    void letsInAnAccessTokenFromALogin() {
        closedPath(authorization(client)).expectStatus().isNotFound();
    }

    // RFC 7235: the scheme's name is case-insensitive.
    @Test
    void letsInTheTokenWhateverTheCaseOfTheScheme() {
        closedPath(authorization(client).replace("Bearer ", "bearer ")).expectStatus().isNotFound();
    }

    // The challenge points to where the gateway describes itself (RFC 9728).
    @Test
    void refusesARequestWithoutATokenWithAChallengeAndProblemDetails() {
        client.get()
                .uri(CLOSED_PATH)
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .valueEquals(WWW_AUTHENTICATE, "Bearer resource_metadata=\"http://127.0.0.1:%d/.well-known/oauth-protected-resource\"".formatted(port))
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .json(NO_TOKEN, JsonCompareMode.STRICT);
    }

    // Open to anyone, and true: an access token goes in the Authorization header, and isn't bound to a client certificate.
    @Test
    void describesItsTokensTruly() {
        client.get().uri("/.well-known/oauth-protected-resource").exchange().expectStatus().isOk().expectBody().json("""
                {"resource": "http://127.0.0.1:%d", "bearer_methods_supported": ["header"], "tls_client_certificate_bound_access_tokens": false}
                """.formatted(port), JsonCompareMode.STRICT);
    }

    // Credentials of another kind, or a token without its scheme, are no access token at all.
    @ParameterizedTest
    @ValueSource(strings = {"this-is-mock", "Basic cmVhZGVyOnRlc3QtcGFzc3dvcmQ=", "Token this-is-mock"})
    void treatsAnotherKindOfAuthorizationAsNoToken(String authorization) {
        closedPath(authorization).expectStatus().isUnauthorized().expectBody().json(NO_TOKEN, JsonCompareMode.STRICT);
    }

    // The mock login's token, #23's token with a _, a JWT nobody signed, and a token that isn't one.
    @ParameterizedTest
    @ValueSource(strings = {"Bearer this-is-mock", "Bearer abc_def", "Bearer eyJhbGciOiJub25lIn0.eyJzdWIiOiJyZWFkZXIifQ.", "Bearer a b"})
    void refusesATokenTheGatewayDidNotSign(String authorization) {
        closedPath(authorization).expectStatus().isUnauthorized().expectBody().json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    // The gateway accepts RS256 with its own key only.
    static Stream<String> tokensSignedBySomeoneElse() {
        return Stream.of(TestTokens.signedWithAnotherKey(), TestTokens.signedWithASharedSecret());
    }

    @ParameterizedTest
    @MethodSource("tokensSignedBySomeoneElse")
    void refusesATokenSignedBySomeoneElse(String token) {
        closedPath("Bearer " + token).expectStatus().isUnauthorized().expectBody().json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    @Test
    void refusesAnExpiredTokenAndSaysWhyInTheChallenge() {
        closedPath("Bearer " + TestTokens.expired(gatewayEncoder))
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .value(WWW_AUTHENTICATE, challenge -> assertThat(challenge).startsWith("Bearer error=\"invalid_token\"").contains("expired"))
                .expectBody()
                .json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    // No clock skew: the gateway signs and checks by the same clock, and a login's last access token stops when the login does.
    @Test
    void refusesATokenSecondsAfterItExpired() {
        closedPath("Bearer " + TestTokens.justExpired(gatewayEncoder)).expectStatus().isUnauthorized().expectBody().json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    // A browser may still send a token that has expired: a public path doesn't read it, so it doesn't stop a new login.
    @Test
    void logsInWhileStillSendingAnExpiredToken() {
        client.post()
                .uri("/api/auth/login")
                .header(AUTHORIZATION, "Bearer " + TestTokens.expired(gatewayEncoder))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", USERNAME, "password", PASSWORD))
                .exchange()
                .expectStatus()
                .isOk();
    }

    // Nor the health check, whatever the header holds.
    @ParameterizedTest
    @ValueSource(strings = {"Bearer this-is-mock", "Bearer a b"})
    void answersTheHealthCheckWhateverTokenItCarries(String authorization) {
        client.get().uri("/actuator/health").header(AUTHORIZATION, authorization).exchange().expectStatus().isOk();
    }
}
