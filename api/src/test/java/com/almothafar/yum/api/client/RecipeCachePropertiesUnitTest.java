package com.almothafar.yum.api.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Without a time to keep answers for, with one longer than SpoonacularTerms.KEEP_AT_MOST, or without a size, the api doesn't start, since Spring Boot binds
// application.yaml to this record at startup.
class RecipeCachePropertiesUnitTest {

    private static final Duration LONGEST = Duration.ofMinutes(59);
    private static final DataSize SIZE = DataSize.ofMegabytes(32);

    private static Stream<Arguments> keepForOutOfBoundsProvider() {
        return Stream.of(
                Arguments.of(Duration.ZERO, "api.recipe-cache.keep-for must be longer than zero and at most PT59M, but is PT0S"),
                Arguments.of(Duration.ofMinutes(-1), "api.recipe-cache.keep-for must be longer than zero and at most PT59M, but is PT-1M"),
                Arguments.of(LONGEST.plusSeconds(1), "api.recipe-cache.keep-for must be longer than zero and at most PT59M, but is PT59M1S"),
                // The hour Spoonacular allows, without the minute left for an answer dropped a little late.
                Arguments.of(Duration.ofHours(1), "api.recipe-cache.keep-for must be longer than zero and at most PT59M, but is PT1H")
        );
    }

    @Test
    void theRecipeCacheNeedsATimeToKeepAnswersFor() {
        assertThatThrownBy(() -> new RecipeCacheProperties(true, null, SIZE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.recipe-cache.keep-for is missing");
    }

    @ParameterizedTest
    @MethodSource("keepForOutOfBoundsProvider")
    void anAnswerIsKeptForLongerThanZeroAndAtMostFiftyNineMinutes(Duration keepFor, String message) {
        assertThatThrownBy(() -> new RecipeCacheProperties(true, keepFor, SIZE)).isInstanceOf(IllegalArgumentException.class).hasMessage(message);
    }

    @Test
    void anAnswerMayBeKeptForFiftyNineMinutes() {
        assertThat(new RecipeCacheProperties(true, LONGEST, SIZE).keepFor()).isEqualTo(LONGEST);
    }

    @Test
    void theRecipeCacheNeedsAMaxSize() {
        assertThatThrownBy(() -> new RecipeCacheProperties(true, LONGEST, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.recipe-cache.max-size is missing");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void theMaxSizeIsMoreThanZero(long bytes) {
        assertThatThrownBy(() -> new RecipeCacheProperties(true, LONGEST, DataSize.ofBytes(bytes)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.recipe-cache.max-size must be more than zero, but is " + bytes + "B");
    }
}
