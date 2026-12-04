package com.almothafar.yum.api.client;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Function;
import java.util.function.Supplier;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

/**
 * Spoonacular's answers to recipe searches and recipe details, kept so that the same request asked for again within the hour costs no points.
 * <p>
 * It keeps the bytes of an answer under the URL the request went to, and {@link SpoonacularClient} reads them into new objects every time. The services
 * change what they are given, such as a recipe's ingredients when some are excluded, and that must not change what the next caller gets. The URL holds
 * everything the answer depends on except the key, which goes in a header, so only exactly the same request finds an answer again.
 * <p>
 * Spoonacular's terms (https://spoonacular.com/food-api/terms, "Prohibitions", last updated April 16, 2026) forbid storing what its API provides, except
 * that "With prior written permission from spoonacular, you may cache user-requested data to improve performance" "(for a maximum of 1 hour)". The FAQ
 * on its pricing page (https://spoonacular.com/food-api/pricing, "Can I cache data?") gives the same sentence without the permission condition, and
 * the api relies on the FAQ, as issue #148 records for the pool of jokes and trivia. So an answer is kept in memory only, for at most an hour, and is
 * dropped once its time is up even when nothing asks for anything; {@link RecipeCacheProperties} can switch it off.
 */
@Slf4j
@Component
public class RecipeCache {
    // Null when switched off.
    private final Cache<URI, byte[]> answers;

    @Autowired
    public RecipeCache(RecipeCacheProperties properties) {
        this(properties, Ticker.systemTicker(), Scheduler.systemScheduler(), ForkJoinPool.commonPool());
    }

    /**
     * @param properties whether it keeps anything, for how long, and how much
     * @param ticker     the time an answer's age is counted in
     * @param scheduler  what drops an answer once its time is up, when nothing asks for anything
     * @param executor   where it drops answers that are too old or too many
     */
    RecipeCache(RecipeCacheProperties properties, Ticker ticker, Scheduler scheduler, Executor executor) {
        this.answers = properties.enabled()
                ? Caffeine.newBuilder()
                        .expireAfterWrite(properties.keepFor())
                        .maximumWeight(properties.maxSize().toBytes())
                        .weigher((URI request, byte[] answer) -> answer.length)
                        .ticker(ticker)
                        .scheduler(scheduler)
                        .executor(executor)
                        .build()
                : null;
    }

    /**
     * Spoonacular's answer to a request, read into new objects: from the bytes kept for exactly the same request, or else from what {@code call}
     * answers. Those are kept only once {@code read} has read them, so neither a call that throws nor an answer the client can't read is answered again.
     *
     * @param request the URL of the request to Spoonacular
     * @param call    asks Spoonacular, when nothing is kept for the request; it answers nothing when Spoonacular's answer had no body
     * @param read    reads an answer's bytes, or nothing, into what the caller wants; it throws for an answer it can't read
     * @param <T>     what the caller wants
     * @return what {@code read} made of the answer
     */
    <T> T answer(URI request, Supplier<byte[]> call, Function<byte[], T> read) {
        if (isNull(answers)) {
            return read.apply(call.get());
        }

        final byte[] kept = answers.getIfPresent(request);
        if (nonNull(kept)) {
            log.debug("Answering {} from the recipe cache", request.getPath());
            return read.apply(kept);
        }

        // Callers asking for the same request at the same time wait for the one call. An answer is read once before it is kept, so one that came from
        // Spoonacular is read twice: far less than the call costs.
        final byte[] answer = answers.get(request, uri -> {
            final byte[] fresh = call.get();
            read.apply(fresh);
            if (nonNull(fresh)) {
                log.debug("Keeping the {} bytes Spoonacular answered to {}", fresh.length, uri.getPath());
            }
            return fresh;
        });
        return read.apply(answer);
    }

    // How many answers it holds now, an answer whose time is up but which nothing has dropped yet among them, for the tests.
    long answersHeld() {
        return isNull(answers) ? 0 : answers.estimatedSize();
    }
}
