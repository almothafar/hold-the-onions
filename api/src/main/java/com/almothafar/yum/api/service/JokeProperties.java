package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

import static java.util.Objects.isNull;

/**
 * Which jokes from Spoonacular the api passes on, and how often it asks for one.
 *
 * @param blockedPhrases words and phrases of a joke about religion. A joke that contains one is skipped: matched as whole words, in any case, and also
 *                       with a trailing {@code s} or {@code 's}, so {@code God} matches {@code gods} and {@code God's} but not {@code goddess}.
 * @param fetchLimit     how often the api may ask, across all callers, every try counted; past it, the api answers the fallback joke
 */
@ConfigurationProperties("api.jokes")
public record JokeProperties(List<String> blockedPhrases, FetchLimit fetchLimit) {

    public JokeProperties {
        blockedPhrases = isNull(blockedPhrases) ? List.of() : List.copyOf(blockedPhrases);
        if (isNull(fetchLimit)) {
            throw new IllegalArgumentException("api.jokes.fetch-limit is missing");
        }
    }
}
