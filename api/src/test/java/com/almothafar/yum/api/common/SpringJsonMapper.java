package com.almothafar.yum.api.common;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.atomic.AtomicReference;

// The JsonMapper Spring Boot builds from the api's application.yaml, the one the api injects, for unit tests that create those classes themselves.
public final class SpringJsonMapper {

    private static final JsonMapper MAPPER = build();

    private SpringJsonMapper() {
    }

    public static JsonMapper get() {
        return MAPPER;
    }

    private static JsonMapper build() {
        final AtomicReference<JsonMapper> mapper = new AtomicReference<>();
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
                .run(context -> mapper.set(context.getBean(JsonMapper.class)));

        return mapper.get();
    }
}
