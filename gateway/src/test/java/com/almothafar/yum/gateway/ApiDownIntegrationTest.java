package com.almothafar.yum.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// With nothing listening where the api should be, a public path fails as a server error, as it did before logins: its error page needs no login.
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "API_URI=http://127.0.0.1:1")
class ApiDownIntegrationTest {

    @LocalServerPort
    private int port;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/trivia/random", "/api/jokes/random", "/api/v3/api-docs"})
    void aPublicPathAnswersAServerErrorWithoutTheApi(String path) {
        client.get().uri(path).exchange().expectStatus().is5xxServerError();
    }
}
