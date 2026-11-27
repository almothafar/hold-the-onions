package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// A limit that would refuse every call, or none, stops the api at startup, where Spring Boot binds application.yaml.
class FetchLimitUnitTest {

    private static Stream<Arguments> invalidLimitsProvider() {
        return Stream.of(
                Arguments.of(0, Duration.ofDays(1), "fetches must be at least 1, but is 0"),
                Arguments.of(-1, Duration.ofDays(1), "fetches must be at least 1, but is -1"),
                Arguments.of(10, Duration.ZERO, "period must be longer than zero, but is PT0S"),
                Arguments.of(10, Duration.ofHours(-1), "period must be longer than zero, but is PT-1H"),
                Arguments.of(10, null, "period must be longer than zero, but is null")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidLimitsProvider")
    void aLimitNeedsAFetchAndAPeriod(int fetches, Duration period, String message) {
        assertThatThrownBy(() -> new FetchLimit(fetches, period)).isInstanceOf(IllegalArgumentException.class).hasMessage(message);
    }

    @Test
    void theJokesNeedALimit() {
        assertThatThrownBy(() -> new JokeProperties(List.of("God"), null)).isInstanceOf(IllegalArgumentException.class).hasMessage("api.jokes.fetch-limit is missing");
    }

    @Test
    void theTriviaNeedsALimit() {
        assertThatThrownBy(() -> new TriviaProperties(null)).isInstanceOf(IllegalArgumentException.class).hasMessage("api.trivia.fetch-limit is missing");
    }
}
