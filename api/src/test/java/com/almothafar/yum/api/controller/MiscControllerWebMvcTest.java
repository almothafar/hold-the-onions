package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.service.MiscService;
import com.almothafar.yum.api.service.PoolProperties;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.TEXT_PLAIN;

// The trivia and jokes the login page shows, over HTTP with the service replaced. The pool's flag comes from application.yaml, which switches it on;
// the slice doesn't scan for configuration properties, so the test asks for it.
@WebMvcTest(MiscController.class)
@EnableConfigurationProperties(PoolProperties.class)
class MiscControllerWebMvcTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MiscService miscService;

    // Past the limit the api answers from the pool without spending a point, so nothing keeps a text and every click asks the api again.
    @Test
    void retrieveRandomJokeAnswersTheJokeAsTextNothingKeeps() {
        when(miscService.tellMeRandomJoke()).thenReturn("Any salad can be a Caesar salad if you stab it enough.");

        assertThat(mvc.get().uri("/jokes/random"))
                .hasStatusOk()
                .hasContentTypeCompatibleWith(TEXT_PLAIN)
                .hasHeader(HttpHeaders.CACHE_CONTROL, "no-store")
                .hasBodyTextEqualTo("Any salad can be a Caesar salad if you stab it enough.");
    }

    @Test
    void retrieveRandomTriviaAnswersTheTriviaAsTextNothingKeeps() {
        when(miscService.tellMeRandomTrivia()).thenReturn("Honey never spoils.");

        assertThat(mvc.get().uri("/trivia/random"))
                .hasStatusOk()
                .hasContentTypeCompatibleWith(TEXT_PLAIN)
                .hasHeader(HttpHeaders.CACHE_CONTROL, "no-store")
                .hasBodyTextEqualTo("Honey never spoils.");
    }

    // With the pool switched off, kept for 30 seconds, by the visitor's own browser only.
    @Nested
    @TestPropertySource(properties = "api.pool.enabled=false")
    class WithThePoolSwitchedOff {

        @Test
        void retrieveRandomJokeAnswersAJokeForThirtySeconds() {
            when(miscService.tellMeRandomJoke()).thenReturn("Any salad can be a Caesar salad if you stab it enough.");

            assertThat(mvc.get().uri("/jokes/random"))
                    .hasStatusOk()
                    .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=30, private")
                    .hasBodyTextEqualTo("Any salad can be a Caesar salad if you stab it enough.");
        }

        @Test
        void retrieveRandomTriviaAnswersTriviaForThirtySeconds() {
            when(miscService.tellMeRandomTrivia()).thenReturn("Honey never spoils.");

            assertThat(mvc.get().uri("/trivia/random"))
                    .hasStatusOk()
                    .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=30, private")
                    .hasBodyTextEqualTo("Honey never spoils.");
        }
    }

    @Test
    void retrieveJokesAsksForASingleRandomJokeInstead() {
        assertThat(mvc.get().uri("/jokes"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=86400")
                .bodyText()
                .startsWith("Don't be greedy");

        verifyNoInteractions(miscService);
    }
}
