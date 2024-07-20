package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.service.MiscService;

import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

import static org.springframework.http.MediaType.TEXT_PLAIN_VALUE;

@RestController
@RequestMapping("/jokes")
@Slf4j
@Validated
public class MiscController {

    private final MiscService miscService;

    @Autowired
    public MiscController(MiscService miscService) {
        this.miscService = miscService;
    }

    @GetMapping(produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Just random daily joke")
    public ResponseEntity<String> retrieveJokes() {

        return ResponseEntity
                .badRequest()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .body("Don't be greedy, you need to ask for a single random joke :) \nadd /random to the end of URL for random one");
    }

    @GetMapping(value = "/random", produces = TEXT_PLAIN_VALUE)
    @Operation(summary = "Just random daily joke")
    public ResponseEntity<String> retrieveRandomJoke() {
        final String joke = miscService.tellMeRandomJoke();

        return ResponseEntity
                .ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.SECONDS))
                .body(joke);
    }
}
