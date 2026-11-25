package com.almothafar.yum.api;

import com.almothafar.yum.api.service.MiscService;
import com.almothafar.yum.api.service.RecipeService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// The problem-details body of each kind of error, from the api running on a port: an exception nothing handles goes through the servlet container's
// error page, which MockMvc doesn't have. Compared strictly, so nothing of an exception reaches the answer, and no instance either: since Spring Framework
// 7.1 nothing fills it with the request path, which isn't what RFC 9457 means by it. The services are replaced, so the key is never sent.
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "SPOONACULAR_API_KEY=MOCK-API-KEY")
class ProblemDetailsIntegrationTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private RecipeService recipeService;

    @MockitoBean
    private MiscService miscService;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port + "/api").build();
    }

    @Test
    void aFailedCallToSpoonacularAnswersAServerErrorWithoutSpoonacularsAnswer() {
        final byte[] body = "{\"status\":\"failure\", \"code\":401,\"message\":\"You are not authorized.\"}".getBytes(StandardCharsets.UTF_8);
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt()))
                .thenThrow(HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, "Unauthorized", HttpHeaders.EMPTY, body, StandardCharsets.UTF_8));

        assertProblem("/recipes?query=pasta", HttpStatus.INTERNAL_SERVER_ERROR, """
                {"status": 500, "title": "Internal Server Error"}
                """);
    }

    @Test
    void aBugAnswersAServerErrorWithoutTheException() {
        when(miscService.tellMeRandomJoke()).thenThrow(new NullPointerException("Cannot invoke \"JsonNode.asString()\" because \"text\" is null"));

        assertProblem("/jokes/random", HttpStatus.INTERNAL_SERVER_ERROR, """
                {"status": 500, "title": "Internal Server Error"}
                """);
    }

    @Test
    void anExceptionMarkedWithAStatusAnswersThatStatus() {
        when(miscService.tellMeRandomJoke()).thenThrow(new Unavailable());

        assertProblem("/jokes/random", HttpStatus.SERVICE_UNAVAILABLE, """
                {"status": 503, "title": "Service Unavailable"}
                """);
    }

    @Test
    void theErrorPageAskedForDirectlyAnswersAServerError() {
        assertProblem("/error", HttpStatus.INTERNAL_SERVER_ERROR, """
                {"status": 500, "title": "Internal Server Error"}
                """);
    }

    @Test
    void aParameterOutOfItsBoundsAnswersABadRequestNamingTheParameter() {
        assertProblem("/recipes?query=pasta&pageNo=0", HttpStatus.BAD_REQUEST, """
                {"status": 400, "title": "Bad Request", "detail": "pageNo: Page number must be greater than 0"}
                """);
    }

    @Test
    void anUnknownRouteAnswersNotFound() {
        assertProblem("/nope", HttpStatus.NOT_FOUND, """
                {"status": 404, "title": "Not Found", "detail": "No static resource nope."}
                """);
    }

    private void assertProblem(String uri, HttpStatus status, String problem) {
        client.get().uri(uri).exchange()
                .expectStatus().isEqualTo(status)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().json(problem, JsonCompareMode.STRICT);
    }

    // Spring answers it through the servlet container's sendError, which reaches the error page with that status. The reason stays out of the answer,
    // as Spring Boot's own error page leaves it out.
    @ResponseStatus(value = HttpStatus.SERVICE_UNAVAILABLE, reason = "Spoonacular's quota is used up")
    private static class Unavailable extends RuntimeException {
    }
}
