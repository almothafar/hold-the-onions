package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.service.MiscService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.TEXT_PLAIN;

// The jokes the login page shows, over HTTP with the service replaced.
@WebMvcTest(MiscController.class)
class MiscControllerWebMvcTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MiscService miscService;

    @Test
    void retrieveRandomJokeAnswersTheJokeAsTextForThirtySeconds() {
        when(miscService.tellMeRandomJoke()).thenReturn("Any salad can be a Caesar salad if you stab it enough.");

        assertThat(mvc.get().uri("/jokes/random"))
                .hasStatusOk()
                .hasContentTypeCompatibleWith(TEXT_PLAIN)
                .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=30")
                .hasBodyTextEqualTo("Any salad can be a Caesar salad if you stab it enough.");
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
