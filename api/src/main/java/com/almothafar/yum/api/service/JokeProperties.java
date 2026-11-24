package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

import static java.util.Objects.isNull;

/**
 * Which jokes from Spoonacular the api passes on.
 *
 * @param blockedPhrases words and phrases of a joke about religion. A joke that contains one is skipped: matched as whole words, in any case, and also
 *                       with a trailing {@code s} or {@code 's}, so {@code God} matches {@code gods} and {@code God's} but not {@code goddess}.
 */
@ConfigurationProperties("api.jokes")
public record JokeProperties(List<String> blockedPhrases) {

    public JokeProperties {
        blockedPhrases = isNull(blockedPhrases) ? List.of() : List.copyOf(blockedPhrases);
    }
}
