package com.almothafar.yum.api;

import com.almothafar.yum.api.service.RecipeServiceImp;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.slf4j.Logger.ROOT_LOGGER_NAME;

// The levels the shipped configuration logs at: INFO, plus DEBUG for our code and Spring's request handling under the dev profile.
// Each test starts an application without beans, so only the logging configuration and application.yaml are read, as the jar reads them.
class LoggingLevelsTest {

    @Test
    void logsAtInfoWithoutAProfile() {
        try (var _ = start()) {
            assertThat(LoggerFactory.getLogger(ROOT_LOGGER_NAME).isInfoEnabled()).isTrue();
            assertThat(LoggerFactory.getLogger(ROOT_LOGGER_NAME).isDebugEnabled()).isFalse();
            assertThat(LoggerFactory.getLogger(RecipeServiceImp.class).isDebugEnabled()).isFalse();
        }
    }

    @Test
    void devProfileLogsOurCodeAndRequestHandlingAtDebug() {
        try (var _ = start("dev")) {
            assertThat(LoggerFactory.getLogger(RecipeServiceImp.class).isDebugEnabled()).isTrue();
            assertThat(LoggerFactory.getLogger(DispatcherServlet.class).isDebugEnabled()).isTrue();
            assertThat(LoggerFactory.getLogger(ROOT_LOGGER_NAME).isDebugEnabled()).isFalse();
        }
    }

    private static ConfigurableApplicationContext start(String... profiles) {
        return new SpringApplicationBuilder(NoBeans.class).web(WebApplicationType.NONE).profiles(profiles).run();
    }

    @Configuration(proxyBeanMethods = false)
    static class NoBeans {
    }
}
