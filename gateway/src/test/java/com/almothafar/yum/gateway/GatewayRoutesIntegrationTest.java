package com.almothafar.yum.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// Which paths the gateway forwards to the api, and which only with a bearer token. A stand-in api answers every request with the path it got.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class GatewayRoutesIntegrationTest {

    private static final HttpServer API = startApi();

    @LocalServerPort
    private int port;

    private RestTestClient client;

    private static HttpServer startApi() {
        try {
            final HttpServer api = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            api.createContext("/", exchange -> {
                final byte[] body = ("the api got " + exchange.getRequestURI().getPath()).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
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
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    // What the login page shows, before anyone has a token.
    @ParameterizedTest
    @ValueSource(strings = {"/api/jokes/random", "/api/trivia/random"})
    void theLoginPagesTextsReachTheApiWithoutAToken(String path) {
        client.get().uri(path).exchange().expectStatus().isOk().expectBody(String.class).isEqualTo("the api got " + path);
    }

    @Test
    void recipesReachTheApiOnlyWithABearerToken() {
        client.get().uri("/api/recipes?query=pasta").exchange().expectStatus().isNotFound();
        client.get()
                .uri("/api/recipes?query=pasta")
                .header(HttpHeaders.AUTHORIZATION, "Bearer this-is-mock")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .isEqualTo("the api got /api/recipes");
    }
}
