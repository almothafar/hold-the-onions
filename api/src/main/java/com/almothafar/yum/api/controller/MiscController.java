package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.service.MiscService;
import com.almothafar.yum.api.service.PoolProperties;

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

// The texts the login page shows before anyone logs in: the gateway routes these paths without an access token.
@RestController
@Slf4j
@Validated
@ApiResponse(responseCode = "500", description = "Internal Server Error",
        content = @Content(mediaType = APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
public class MiscController {
    // With the pool switched off, a second click within 30 seconds doesn't spend a point of quota. Only the visitor's own browser keeps the text:
    // Spoonacular's terms don't let the api keep what it fetched without Spoonacular's written permission, nor a shared cache on its behalf.
    private static final CacheControl BROWSER_ONLY_FOR_30_SECONDS = CacheControl.maxAge(30, TimeUnit.SECONDS).cachePrivate();
    // With the pool switched on, past the limit the api answers from it without spending a point, so every click asks the api for another text.
    private static final CacheControl ASK_AGAIN_EVERY_TIME = CacheControl.noStore();

    private final MiscService miscService;
    // How long the jokes and trivia may be kept, which turns on whether the api keeps them itself.
    private final CacheControl textCacheControl;

    @Autowired
    public MiscController(MiscService miscService, PoolProperties poolProperties) {
        this.miscService = miscService;
        this.textCacheControl = poolProperties.enabled() ? ASK_AGAIN_EVERY_TIME : BROWSER_ONLY_FOR_30_SECONDS;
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
    @Operation(summary = "Just random daily joke", description = "Skips a joke about religion and asks Spoonacular for another, up to 3 tries in all. "
            + "Each try costs a point of Spoonacular's quota, so the api makes only so many in a set period, for all callers (api.jokes.fetch-limit), "
            + "and none while fewer points of the day's quota are left than a reserve kept for searches (api.quota.reserve). "
            + "Without a new joke, past that limit, below that reserve or after 3 jokes about religion, it answers one it fetched in the last hour "
            + "if the pool is switched on (api.pool.enabled), otherwise a fallback joke.")
    // Declared, because the class declares a response and springdoc then infers none.
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @SpoonacularFailureResponses
    public ResponseEntity<String> retrieveRandomJoke() {
        final String joke = miscService.tellMeRandomJoke();

        return ResponseEntity.ok().cacheControl(textCacheControl).body(joke);
    }

    @GetMapping(value = "/trivia/random", produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Random food trivia", description = "What the login page shows first, since Spoonacular's jokes are for adults. "
            + "Costs a point of Spoonacular's quota, so the api asks only so many times in a set period, for all callers (api.trivia.fetch-limit), "
            + "and not at all while fewer points of the day's quota are left than a reserve kept for searches (api.quota.reserve). "
            + "Past that limit or below that reserve, it answers without asking: trivia it fetched in the last hour if the pool is switched on "
            + "(api.pool.enabled), otherwise a fallback text.")
    // Declared, because the class declares a response and springdoc then infers none.
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @SpoonacularFailureResponses
    public ResponseEntity<String> retrieveRandomTrivia() {
        final String trivia = miscService.tellMeRandomTrivia();

        return ResponseEntity.ok().cacheControl(textCacheControl).body(trivia);
    }
}
