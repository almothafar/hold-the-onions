package com.almothafar.yum.gateway.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;

import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;
import static com.almothafar.yum.gateway.common.TestLogin.bearerToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;

// Which access tokens the gateway accepts, and what it answers without one. A closed path no route serves shows it without an api behind the gateway:
// a request the gateway lets in gets the 404 of a path nobody serves, and one it refuses gets a 401.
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

    private static String sign(JwtEncoder encoder, Instant issuedAt, Duration lifetime) {
        final JwtClaimsSet claims = JwtClaimsSet.builder().subject(USERNAME).issuedAt(issuedAt).expiresAt(issuedAt.plus(lifetime)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    @Test
    void letsInAnAccessTokenFromALogin() {
        closedPath(bearerToken(client)).expectStatus().isNotFound();
    }

    // RFC 7235: the scheme's name is case-insensitive.
    @Test
    void letsInTheTokenWhateverTheCaseOfTheScheme() {
        closedPath(bearerToken(client).replace("Bearer ", "bearer ")).expectStatus().isNotFound();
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

    // The mock login's token, a JWT nobody signed, and a token that isn't one.
    @ParameterizedTest
    @ValueSource(strings = {"Bearer this-is-mock", "Bearer eyJhbGciOiJub25lIn0.eyJzdWIiOiJyZWFkZXIifQ.", "Bearer a b"})
    void refusesATokenTheGatewayDidNotSign(String authorization) {
        closedPath(authorization).expectStatus().isUnauthorized().expectBody().json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    @Test
    void refusesATokenSignedWithAnotherKey() throws NoSuchAlgorithmException {
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        final KeyPair otherKeys = generator.generateKeyPair();
        final JwtEncoder otherEncoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) otherKeys.getPublic(), (RSAPrivateKey) otherKeys.getPrivate()).build();

        final String foreign = sign(otherEncoder, Instant.now(), Duration.ofMinutes(15));

        closedPath("Bearer " + foreign).expectStatus().isUnauthorized().expectBody().json(BAD_TOKEN, JsonCompareMode.STRICT);
    }

    // Spring Security allows a minute of clock skew, so this one expired two minutes ago.
    @Test
    void refusesAnExpiredTokenAndSaysWhyInTheChallenge() {
        final String expired = sign(gatewayEncoder, Instant.now().minus(Duration.ofMinutes(17)), Duration.ofMinutes(15));

        closedPath("Bearer " + expired)
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .value(WWW_AUTHENTICATE, challenge -> assertThat(challenge).startsWith("Bearer error=\"invalid_token\"").contains("expired"))
                .expectBody()
                .json(BAD_TOKEN, JsonCompareMode.STRICT);
    }
}
