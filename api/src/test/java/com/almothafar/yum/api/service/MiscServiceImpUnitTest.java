package com.almothafar.yum.api.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Spoonacular is replaced on the service's own RestClient, as in RecipeServiceImpUnitTest.
class MiscServiceImpUnitTest {

    private MockRestServiceServer spoonacular;

    private MiscServiceImp miscService;

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        miscService = new MiscServiceImp(restClientBuilder, "MOCK-API-KEY");
    }

    @AfterEach
    void verifySpoonacularRequests() {
        spoonacular.verify();
    }

    @Test
    void tellMeRandomJokeSendsTheKeyAndReturnsTheJokeText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andRespond(withSuccess("""
                        {"text": "Any salad can be a Caesar salad if you stab it enough."}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("Any salad can be a Caesar salad if you stab it enough.");
    }

    @Test
    void tellMeRandomJokeFallsBackWhenTheJokeTextIsNull() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andRespond(withSuccess("""
                        {"text": null}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }
}
