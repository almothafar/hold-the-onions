package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Without a fetch limit the api doesn't start, since Spring Boot binds application.yaml to this record at startup.
class JokePropertiesUnitTest {

    @Test
    void theJokesNeedAFetchLimit() {
        assertThatThrownBy(() -> new JokeProperties(List.of("God"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.jokes.fetch-limit is missing");
    }
}
