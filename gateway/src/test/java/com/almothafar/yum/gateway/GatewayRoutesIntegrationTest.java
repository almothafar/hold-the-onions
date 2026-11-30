package com.almothafar.yum.gateway;

import com.almothafar.yum.gateway.common.TestTokens;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static com.almothafar.yum.gateway.common.TestLogin.authorization;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.http.HttpHeaders.ORIGIN;

// Which requests the gateway forwards to the api, which only with a valid access token, and that what it forwards arrives unchanged.
// A stand-in api records the last request it got. AccessTokenIntegrationTest has which tokens are valid.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class GatewayRoutesIntegrationTest {

    private static final AtomicReference<ApiRequest> API_GOT = new AtomicReference<>();

    // What the api sends with a joke or trivia, so that a browser asks for another no more than twice a minute.
    private static final String API_CACHE_CONTROL = "max-age=30, private";

    private static final HttpServer API = startApi();

    @LocalServerPort
    private int port;

    @Autowired
    private JwtEncoder gatewayEncoder;

    private RestTestClient client;

    private String authorization;

    // The path as it arrived, the query parameters as the api's servlet container decodes them, and the Authorization header.
    private record ApiRequest(String path, MultiValueMap<String, String> query, String authorization) {
    }

    private static HttpServer startApi() {
        try {
            final HttpServer api = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            api.createContext("/", exchange -> {
                final URI uri = exchange.getRequestURI();
                API_GOT.set(new ApiRequest(uri.getRawPath(), decodedQuery(uri), exchange.getRequestHeaders().getFirst(AUTHORIZATION)));
                exchange.getResponseHeaders().set(CACHE_CONTROL, API_CACHE_CONTROL);
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            api.start();
            return api;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // A + is a space and %XX is the byte it names, as for any form-encoded query.
    private static MultiValueMap<String, String> decodedQuery(URI uri) {
        final MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        UriComponentsBuilder.fromUri(uri).build().getQueryParams().forEach((name, values) -> values.forEach(value -> query.add(decode(name), decode(value))));
        return query;
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    @DynamicPropertySource
    static void apiUri(DynamicPropertyRegistry registry) {
        registry.add("API_URI", () -> "http://127.0.0.1:" + API.getAddress().getPort());
    }

    @AfterAll
    static void stopApi() {
        API.stop(0);
    }

    @BeforeEach
    void setUp() {
        API_GOT.set(null);
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
        authorization = authorization(client);
    }

    // What the login page shows before anyone has a token, and the api's documentation.
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/jokes", "/api/jokes/random", "/api/trivia/random",
            "/api/swagger-ui/index.html", "/api/v3/api-docs", "/api/v3/api-docs/swagger-config"})
    void publicPathsReachTheApiWithoutAToken(String path) {
        client.get().uri(path).exchange().expectStatus().isOk();

        assertThat(API_GOT.get().path()).isEqualTo(path);
    }

    // A public path doesn't read the Authorization header, so a token that has expired, or was never valid, doesn't stop it.
    @ParameterizedTest
    @ValueSource(strings = {"/api/jokes/random", "/api/trivia/random", "/api/v3/api-docs"})
    void publicPathsReachTheApiWhateverTokenTheyCarry(String path) {
        client.get().uri(path).header(AUTHORIZATION, "Bearer this-is-mock").exchange().expectStatus().isOk();

        assertThat(API_GOT.get().path()).isEqualTo(path);
    }

    // The spec and Swagger UI are public and send no credentials, so a page on any origin may read them: one Access-Control-Allow-Origin, *, whether
    // or not the request says where it comes from.
    @ParameterizedTest
    @ValueSource(strings = {"/api/swagger-ui/index.html", "/api/v3/api-docs"})
    void letsAPageOnAnyOriginReadTheApiDocumentation(String path) {
        client.get().uri(path).exchange().expectStatus().isOk().expectHeader().valueEquals(ACCESS_CONTROL_ALLOW_ORIGIN, "*");
        client.get()
                .uri(path)
                .header(ORIGIN, "https://editor.example")
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(ACCESS_CONTROL_ALLOW_ORIGIN, "*");
    }

    // Spring Security asks that nothing it answers is stored, but only where the answer doesn't say so itself.
    @ParameterizedTest
    @ValueSource(strings = {"/api/jokes/random", "/api/trivia/random"})
    void passesOnHowLongTheApiSaysAJokeOrTriviaMayBeKept(String path) {
        client.get().uri(path).exchange().expectStatus().isOk().expectHeader().valueEquals(CACHE_CONTROL, API_CACHE_CONTROL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/recipes?query=pasta", "/api/recipes/716429"})
    void recipesDoNotReachTheApiWithoutAToken(String path) {
        client.get().uri(path).exchange().expectStatus().isUnauthorized();

        assertThat(API_GOT.get()).isNull();
    }

    // The mock login's token, that token or credentials of another kind without the Bearer scheme, and tokens signed by someone else.
    static Stream<String> invalidAuthorizations() {
        return Stream.of(
                "Bearer this-is-mock",
                "this-is-mock",
                "Basic dXNlcjpwYXNzd29yZA==",
                "Token this-is-mock",
                "Bearer " + TestTokens.signedWithAnotherKey(),
                "Bearer " + TestTokens.signedWithASharedSecret());
    }

    @ParameterizedTest
    @MethodSource("invalidAuthorizations")
    void recipesDoNotReachTheApiWithoutAValidToken(String invalidAuthorization) {
        client.get().uri("/api/recipes?query=pasta").header(AUTHORIZATION, invalidAuthorization).exchange().expectStatus().isUnauthorized();

        assertThat(API_GOT.get()).isNull();
    }

    @Test
    void recipesDoNotReachTheApiWithAnExpiredToken() {
        final String expired = "Bearer " + TestTokens.expired(gatewayEncoder);

        client.get().uri("/api/recipes/716429").header(AUTHORIZATION, expired).exchange().expectStatus().isUnauthorized();

        assertThat(API_GOT.get()).isNull();
    }

    // Encoded as the UI's axios sends it: a space as +, commas as they are, anything else as %XX. The gateway decodes the query and encodes it again,
    // so the api must read the same values, + and & inside a value included.
    @Test
    void aSearchReachesTheApiWithItsParametersAndTokenUnchanged() {
        final String search = "/api/recipes?query=mac+%26+cheese&includeIngredients=tomato,%7Bbasil%7D&excludeIngredients=salt%2Bpepper"
                + "&titleMatch=cr%C3%A8me+br%C3%BBl%C3%A9e&pageNo=2&pageSize=12";

        client.get().uri(URI.create("http://127.0.0.1:" + port + search)).header(AUTHORIZATION, authorization).exchange().expectStatus().isOk();

        final ApiRequest got = API_GOT.get();
        assertThat(got.path()).isEqualTo("/api/recipes");
        assertThat(got.query()).containsExactly(
                entry("query", List.of("mac & cheese")),
                entry("includeIngredients", List.of("tomato,{basil}")),
                entry("excludeIngredients", List.of("salt+pepper")),
                entry("titleMatch", List.of("crème brûlée")),
                entry("pageNo", List.of("2")),
                entry("pageSize", List.of("12")));
        assertThat(got.authorization()).isEqualTo(authorization);
    }

    @Test
    void recipeDetailsReachTheApiWithTheirPathUnchanged() {
        client.get().uri("/api/recipes/716429").header(AUTHORIZATION, authorization).exchange().expectStatus().isOk();

        assertThat(API_GOT.get().path()).isEqualTo("/api/recipes/716429");
    }

    // A JWT is base64url, so it may hold a _, which the mock login's header pattern refused (#23). A run of ? encodes with one wherever it falls.
    @Test
    void aTokenWithAnUnderscoreReachesTheApi() {
        final String token = TestTokens.signedFor(gatewayEncoder, "reader????");

        assertThat(token).contains("_");
        client.get().uri("/api/recipes/716429").header(AUTHORIZATION, "Bearer " + token).exchange().expectStatus().isOk();
        assertThat(API_GOT.get().authorization()).isEqualTo("Bearer " + token);
    }

    // Nothing else of the api is open through the gateway: not its error page, and not a path without the /api prefix. They need a login like any
    // path not in gateway.auth.public-paths, and with one, no route serves them.
    @ParameterizedTest
    @ValueSource(strings = {"/", "/api", "/api/error", "/api/actuator/health", "/recipes?query=pasta"})
    void otherPathsDoNotReachTheApi(String path) {
        client.get().uri(path).exchange().expectStatus().isUnauthorized();
        client.get().uri(path).header(AUTHORIZATION, authorization).exchange().expectStatus().isNotFound();

        assertThat(API_GOT.get()).isNull();
    }
}
