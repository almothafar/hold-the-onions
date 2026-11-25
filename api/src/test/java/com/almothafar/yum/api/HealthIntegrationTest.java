package com.almothafar.yum.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// What the image's health check asks for, and that nothing else of Actuator is open. The key is one Spoonacular would refuse: health doesn't ask it.
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "SPOONACULAR_API_KEY=MOCK-API-KEY")
class HealthIntegrationTest {

    @LocalServerPort
    private int port;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port + "/api").build();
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

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/configprops", "/actuator/beans", "/actuator/mappings", "/actuator/loggers"})
    void noOtherActuatorEndpointIsOpen(String path) {
        client.get().uri(path).exchange().expectStatus().isNotFound();
    }
}
