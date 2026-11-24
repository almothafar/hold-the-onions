package com.almothafar.yum.api.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.node.ObjectNode;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static java.util.Objects.isNull;
import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.UNICODE_CASE;
import static java.util.stream.Collectors.joining;

@Slf4j
@Component
public class MiscServiceImp extends AbstractSpoonacularService implements MiscService {
    private static final String SPOONACULAR_JOKES_URL = "/food/jokes/random";
    private static final String SPOONACULAR_TRIVIA_URL = "/food/trivia/random";
    private static final String FALLBACK_JOKE = "No joke for today :(";
    private static final String FALLBACK_TRIVIA = "No trivia for today :(";
    // Each try costs a point of Spoonacular's quota.
    private static final int JOKE_TRIES = 3;

    private final List<BlockedPhrase> blockedPhrases;

    public MiscServiceImp(
            RestClient.Builder restClientBuilder,
            @Value("${SPOONACULAR_API_KEY:}") String apiKey,
            JokeProperties jokeProperties
    ) {
        super(restClientBuilder, apiKey);
        this.blockedPhrases = jokeProperties.blockedPhrases().stream().map(BlockedPhrase::of).toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String tellMeRandomJoke() {
        for (int tryNo = 1; tryNo <= JOKE_TRIES; tryNo++) {
            final String joke = randomText(SPOONACULAR_JOKES_URL, FALLBACK_JOKE);
            final Optional<BlockedPhrase> blockedPhrase = blockedPhrases.stream().filter(phrase -> phrase.isIn(joke)).findFirst();
            if (blockedPhrase.isEmpty()) {
                return joke;
            }

            log.info("Skipped a joke about religion, try {} of {}: it says \"{}\"", tryNo, JOKE_TRIES, blockedPhrase.get().phrase());
        }

        log.info("All {} jokes were about religion; answering the fallback joke", JOKE_TRIES);
        return FALLBACK_JOKE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String tellMeRandomTrivia() {
        return randomText(SPOONACULAR_TRIVIA_URL, FALLBACK_TRIVIA);
    }

    // Spoonacular's random joke and random trivia both answer {"text": ...}.
    private String randomText(String url, String fallback) {
        log.info("Retrieving {}", url);

        final ObjectNode response = restClient.get()
                .uri(url)
                .retrieve()
                .body(ObjectNode.class);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Spoonacular answered " + url + " without a body");
        }

        return response.path("text").asString(fallback);
    }

    // A phrase of JokeProperties, as whole words in any case, with a trailing s or 's: "God" finds "gods" and "God's", not "goddess" or "Godiva".
    private record BlockedPhrase(String phrase, Pattern pattern) {

        private static BlockedPhrase of(String phrase) {
            // A blank phrase would find a place in every joke, and every joke would cost three points of quota.
            if (phrase.isBlank()) {
                throw new IllegalArgumentException("api.jokes.blocked-phrases has a blank phrase, which would block every joke");
            }

            final String words = Arrays.stream(phrase.strip().split("\\s+")).map(Pattern::quote).collect(joining("\\s+"));
            // An apostrophe isn't a letter, so "God's" already ends the word.
            final Pattern pattern = Pattern.compile("(?<![\\p{L}\\p{N}])" + words + "s?(?![\\p{L}\\p{N}])", CASE_INSENSITIVE | UNICODE_CASE);

            return new BlockedPhrase(phrase, pattern);
        }

        private boolean isIn(String text) {
            return pattern.matcher(text).find();
        }
    }
}
