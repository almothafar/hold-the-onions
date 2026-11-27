package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Without a fetch limit the api doesn't start, since Spring Boot binds application.yaml to this record at startup.
class TriviaPropertiesUnitTest {

    @Test
    void theTriviaNeedsAFetchLimit() {
        assertThatThrownBy(() -> new TriviaProperties(null)).isInstanceOf(IllegalArgumentException.class).hasMessage("api.trivia.fetch-limit is missing");
    }
}
