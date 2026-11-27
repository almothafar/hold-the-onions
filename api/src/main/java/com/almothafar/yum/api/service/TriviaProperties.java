package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How the api asks Spoonacular for trivia.
 *
 * @param fetchLimit how often the api may ask, across all callers; past it, the api answers trivia from the {@link TextPool} or the fallback text
 */
@ConfigurationProperties("api.trivia")
public record TriviaProperties(FetchLimit fetchLimit) {

    public TriviaProperties {
        FetchLimit.requirePresent(fetchLimit, "api.trivia.fetch-limit");
    }
}
