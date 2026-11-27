package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import static java.util.Objects.isNull;

/**
 * How the api asks Spoonacular for trivia.
 *
 * @param fetchLimit how often the api may ask, across all callers; past it, the api answers the fallback text
 */
@ConfigurationProperties("api.trivia")
public record TriviaProperties(FetchLimit fetchLimit) {

    public TriviaProperties {
        if (isNull(fetchLimit)) {
            throw new IllegalArgumentException("api.trivia.fetch-limit is missing");
        }
    }
}
