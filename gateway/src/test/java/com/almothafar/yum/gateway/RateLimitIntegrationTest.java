package com.almothafar.yum.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.almothafar.yum.gateway.common.TestLogin.authorization;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;

// The limit of 10 recipe requests a minute per client, in application.yaml, against a stand-in api that counts what reaches it. Every test is a client
// of its own, named by the address in X-Forwarded-For, since the counts last as long as the gateway does.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class RateLimitIntegrationTest {

    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private static final AtomicInteger API_GOT = new AtomicInteger();

    private static final HttpServer API = startApi();

    @LocalServerPort
    private int port;

    private RestTestClient client;

    private String authorization;

    private static HttpServer startApi() {
        try {
            final HttpServer api = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            api.createContext("/", exchange -> {
                API_GOT.incrementAndGet();
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            api.start();
            return api;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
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
        API_GOT.set(0);
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
        authorization = authorization(client);
    }

    private RestTestClient.ResponseSpec recipes(String path, String clientAddress) {
        return client.get().uri(path).header(AUTHORIZATION, authorization).header(X_FORWARDED_FOR, clientAddress).exchange();
    }

    // Searches and details count together.
    private void useUpTheMinute(String clientAddress) {
        for (int request = 0; request < 10; request++) {
            recipes(request % 2 == 0 ? "/api/recipes?query=pasta" : "/api/recipes/716429", clientAddress).expectStatus().isOk();
        }
    }

    @Test
    void refusesTheEleventhRecipeRequestInAMinuteWithRetryAfterAndProblemDetails() {
        useUpTheMinute("203.0.113.1");

        final var refused = recipes("/api/recipes/716429", "203.0.113.1").expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        final String retryAfter = refused.returnResult().getResponseHeaders().getFirst(RETRY_AFTER);
        assertThat(retryAfter).isNotNull();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 6L);
        refused.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON).expectBody().json("""
                {"status": 429, "title": "Too Many Requests",
                 "detail": "Too many requests from this client, which may make 10 a minute and 30 a day; try again in %s seconds"}
                """.formatted(retryAfter), JsonCompareMode.STRICT);
        assertThat(API_GOT).hasValue(10);
    }

    @Test
    void letsAnotherClientThroughWhileOneIsRefused() {
        useUpTheMinute("203.0.113.2");
        recipes("/api/recipes?query=pasta", "203.0.113.2").expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        recipes("/api/recipes?query=pasta", "198.51.100.2").expectStatus().isOk();
    }

    // A request without a valid access token is refused before it reaches the route, so it isn't counted.
    @Test
    void doesNotCountARecipeRequestWithoutAToken() {
        for (int request = 0; request < 10; request++) {
            client.get().uri("/api/recipes?query=pasta").header(X_FORWARDED_FOR, "203.0.113.3").exchange().expectStatus().isUnauthorized();
        }

        useUpTheMinute("203.0.113.3");
    }

    // The login page's text and the api's documentation have no limit here, even for a client the recipes refuse: the api limits how often it asks
    // Spoonacular for jokes and trivia.
    @Test
    void doesNotLimitOtherRoutes() {
        useUpTheMinute("203.0.113.4");

        for (final String path : List.of("/api/jokes/random", "/api/trivia/random", "/api/v3/api-docs", "/api/swagger-ui/index.html")) {
            for (int request = 0; request < 15; request++) {
                client.get().uri(path).header(X_FORWARDED_FOR, "203.0.113.4").exchange().expectStatus().isOk();
            }
        }
    }
}
