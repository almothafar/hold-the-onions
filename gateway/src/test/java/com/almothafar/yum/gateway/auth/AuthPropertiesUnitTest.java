package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.AuthProperties.User;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AuthPropertiesUnitTest {

    private static final Duration LIFETIME = Duration.ofMinutes(15);

    private static final List<String> PUBLIC_PATHS = List.of("/api/jokes/**");

    private static final User READER = new User("reader", "test-password-1");

    private static final String NO_USER = "No user is set, so nobody could log in: set GATEWAY_AUTH_USERS_0_USERNAME and GATEWAY_AUTH_USERS_0_PASSWORD";

    // Each message names what to set, and none repeats a password.
    static Stream<Arguments> wrongSettings() {
        return Stream.of(
                arguments(null, LIFETIME, PUBLIC_PATHS, NO_USER),
                arguments(List.of(), LIFETIME, PUBLIC_PATHS, NO_USER),
                arguments(List.of(READER, new User(null, "test-password-1")), LIFETIME, PUBLIC_PATHS,
                        "User 1 has no username: set GATEWAY_AUTH_USERS_1_USERNAME"),
                arguments(List.of(new User(" ", "test-password-1")), LIFETIME, PUBLIC_PATHS, "User 0 has no username: set GATEWAY_AUTH_USERS_0_USERNAME"),
                arguments(List.of(new User("reader", null)), LIFETIME, PUBLIC_PATHS, "User reader has no password: set GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(new User("reader", "")), LIFETIME, PUBLIC_PATHS, "User reader has no password: set GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(new User("reader", "é".repeat(37))), LIFETIME, PUBLIC_PATHS,
                        "User reader has a password longer than 72 bytes, more than can be checked: shorten GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(READER, new User("reader", "test-password-2")), LIFETIME, PUBLIC_PATHS, "User reader is set more than once"),
                arguments(List.of(READER), null, PUBLIC_PATHS, "gateway.auth.access-token-lifetime must be longer than 0, but is null"),
                arguments(List.of(READER), Duration.ZERO, PUBLIC_PATHS, "gateway.auth.access-token-lifetime must be longer than 0, but is PT0S"),
                arguments(List.of(READER), LIFETIME, null, "gateway.auth.public-paths is missing"));
    }

    @ParameterizedTest
    @MethodSource("wrongSettings")
    void refusesWrongSettings(List<User> users, Duration lifetime, List<String> publicPaths, String message) {
        assertThatIllegalArgumentException().isThrownBy(() -> new AuthProperties(users, lifetime, publicPaths)).withMessage(message);
    }

    // 36 letters é are 72 bytes in UTF-8, as much as a password may have; 37 are too many above.
    @Test
    void takesAPasswordOf72Bytes() {
        assertThat(new AuthProperties(List.of(new User("reader", "é".repeat(36))), LIFETIME, PUBLIC_PATHS).users()).hasSize(1);
    }

    @Test
    void printsAUserWithoutThePassword() {
        assertThat(new AuthProperties(List.of(READER), LIFETIME, PUBLIC_PATHS).toString()).contains("reader").doesNotContain("test-password-1");
    }
}
