package com.almothafar.yum.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import static com.almothafar.yum.gateway.common.TestLogin.authorization;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;

// What the image's health check asks for, and that nothing else of Actuator is open. No api runs here: the gateway is healthy without one.
@SpringBootTest(webEnvironment = RANDOM_PORT)
class HealthIntegrationTest {

    @LocalServerPort
    private int port;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void readinessAnswersUp() {
        client.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk().expectBody().json("""
                {"status": "UP"}
                """, JsonCompareMode.STRICT);
    }

    // The status alone, without the components behind it.
    @Test
    void healthShowsNoDetails() {
        client.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("UP")
                .jsonPath("$.components")
                .doesNotExist();
    }

    // Not even after a login: they need one, like any path not in gateway.auth.public-paths, and with one they aren't there.
    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/configprops", "/actuator/beans", "/actuator/mappings", "/actuator/loggers"})
    void noOtherActuatorEndpointIsOpen(String path) {
        client.get().uri(path).exchange().expectStatus().isUnauthorized();
        client.get().uri(path).header(AUTHORIZATION, authorization(client)).exchange().expectStatus().isNotFound();
    }
}
