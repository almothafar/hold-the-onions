package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.service.MiscService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;
import static org.springframework.http.MediaType.TEXT_PLAIN_VALUE;

// The texts the login page shows before anyone logs in: the gateway routes these paths without a bearer token.
@RestController
@Slf4j
@Validated
@ApiResponse(responseCode = "500", description = "Internal Server Error",
        content = @Content(mediaType = APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
public class MiscController {
    // A second click within 30 seconds doesn't spend a point of quota. Only the visitor's own browser keeps the text: Spoonacular's terms don't let the api
    // keep what it fetched without Spoonacular's written permission, nor a shared cache on its behalf.
    private static final CacheControl BROWSER_ONLY_FOR_30_SECONDS = CacheControl.maxAge(30, TimeUnit.SECONDS).cachePrivate();

    private final MiscService miscService;

    @Autowired
    public MiscController(MiscService miscService) {
        this.miscService = miscService;
    }

    @GetMapping(value = "/jokes", produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Just random daily joke")
    @ApiResponse(responseCode = "400", description = "Always: the joke is at /jokes/random", content = @Content(mediaType = TEXT_PLAIN_VALUE))
    public ResponseEntity<String> retrieveJokes() {

        return ResponseEntity
                .badRequest()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .body("Don't be greedy, you need to ask for a single random joke :) \nadd /random to the end of URL for random one");
    }

    @GetMapping(value = "/jokes/random", produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Just random daily joke", description = "Skips a joke about religion and asks Spoonacular for another, up to 3 tries in all, "
            + "then answers a fallback joke. Each try costs a point of Spoonacular's quota, so the api makes only so many in a day, "
            + "for all callers (api.jokes.fetch-limit), and past that answers the fallback joke without asking.")
    // Declared, because the class declares a response and springdoc then infers none.
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @SpoonacularFailureResponses
    public ResponseEntity<String> retrieveRandomJoke() {
        final String joke = miscService.tellMeRandomJoke();

        return ResponseEntity
                .ok()
                .cacheControl(BROWSER_ONLY_FOR_30_SECONDS)
                .body(joke);
    }

    @GetMapping(value = "/trivia/random", produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Random food trivia", description = "What the login page shows first, since Spoonacular's jokes are for adults. "
            + "Costs a point of Spoonacular's quota, so the api asks only so many times in a day, for all callers (api.trivia.fetch-limit), "
            + "and past that answers a fallback text without asking.")
    // Declared, because the class declares a response and springdoc then infers none.
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @SpoonacularFailureResponses
    public ResponseEntity<String> retrieveRandomTrivia() {
        final String trivia = miscService.tellMeRandomTrivia();

        return ResponseEntity
                .ok()
                .cacheControl(BROWSER_ONLY_FOR_30_SECONDS)
                .body(trivia);
    }
}
