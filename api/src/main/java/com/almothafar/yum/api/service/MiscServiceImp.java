package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.InstantSource;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.UNICODE_CASE;
import static java.util.stream.Collectors.joining;

@Slf4j
@Service
public class MiscServiceImp implements MiscService {
    private static final String FALLBACK_JOKE = "No joke for today :(";
    private static final String FALLBACK_TRIVIA = "No trivia for today :(";
    // Each try costs a point of Spoonacular's quota.
    private static final int JOKE_TRIES = 3;

    private final SpoonacularClient spoonacular;
    private final List<BlockedPhrase> blockedPhrases;
    // Spoonacular's terms don't let the api keep what it fetched, so past a limit there is only the fallback to answer.
    private final FetchLimiter jokeFetches;
    private final FetchLimiter triviaFetches;

    public MiscServiceImp(SpoonacularClient spoonacular, JokeProperties jokeProperties, TriviaProperties triviaProperties, InstantSource time) {
        this.spoonacular = spoonacular;
        this.blockedPhrases = jokeProperties.blockedPhrases().stream().map(BlockedPhrase::of).toList();
        this.jokeFetches = new FetchLimiter("jokes", jokeProperties.fetchLimit(), time);
        this.triviaFetches = new FetchLimiter("trivia", triviaProperties.fetchLimit(), time);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String tellMeRandomJoke() {
        for (int tryNo = 1; tryNo <= JOKE_TRIES; tryNo++) {
            // Nothing past the limit, or when Spoonacular's answer has no text.
            final Optional<String> answer = jokeFetches.fetch(spoonacular::randomJoke);
            if (answer.isEmpty()) {
                return FALLBACK_JOKE;
            }

            final String joke = answer.get();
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
        return triviaFetches.fetch(spoonacular::randomTrivia).orElse(FALLBACK_TRIVIA);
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
