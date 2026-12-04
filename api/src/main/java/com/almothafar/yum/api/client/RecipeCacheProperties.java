package com.almothafar.yum.api.client;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

import static java.util.Objects.isNull;

/**
 * Whether and for how long the api keeps Spoonacular's answers to recipe searches and recipe details; see {@link RecipeCache}.
 *
 * @param enabled switched on, the same request asked for again within {@code keepFor} is answered from what the api kept; switched off, as it is when
 *                nothing sets it, the api keeps nothing
 * @param keepFor how long an answer is kept, longer than zero and at most an hour, the longest Spoonacular's terms and FAQ allow
 * @param maxSize how much the kept answers may weigh together, more than zero
 */
@ConfigurationProperties("api.recipe-cache")
public record RecipeCacheProperties(boolean enabled, Duration keepFor, DataSize maxSize) {
    // The longest Spoonacular's terms and FAQ let the api keep what it fetched.
    static final Duration LONGEST = Duration.ofHours(1);

    public RecipeCacheProperties {
        if (isNull(keepFor)) {
            throw new IllegalArgumentException("api.recipe-cache.keep-for is missing");
        }
        if (!keepFor.isPositive() || keepFor.compareTo(LONGEST) > 0) {
            throw new IllegalArgumentException("api.recipe-cache.keep-for must be longer than zero and at most an hour, but is " + keepFor);
        }
        if (isNull(maxSize)) {
            throw new IllegalArgumentException("api.recipe-cache.max-size is missing");
        }
        if (maxSize.toBytes() <= 0) {
            throw new IllegalArgumentException("api.recipe-cache.max-size must be more than zero, but is " + maxSize);
        }
    }
}
