package com.almothafar.yum.gateway.auth;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AuthPropertiesUnitTest {

    private static final Duration FIFTEEN_MINUTES = Duration.ofMinutes(15);

    private static final Duration EIGHT_HOURS = Duration.ofHours(8);

    private static final List<String> PUBLIC_PATHS = List.of("/api/auth/**");

    private static final String NO_PUBLIC_PATH = "gateway.auth.public-paths is missing, but the login at least must be open";

    static Stream<Arguments> wrongSettings() {
        return Stream.of(
                arguments(null, EIGHT_HOURS, PUBLIC_PATHS, "gateway.auth.access-token-lifetime must be longer than 0, but is null"),
                arguments(Duration.ZERO, EIGHT_HOURS, PUBLIC_PATHS, "gateway.auth.access-token-lifetime must be longer than 0, but is PT0S"),
                arguments(Duration.ofMinutes(-15), EIGHT_HOURS, PUBLIC_PATHS, "gateway.auth.access-token-lifetime must be longer than 0, but is PT-15M"),
                arguments(FIFTEEN_MINUTES, null, PUBLIC_PATHS, "gateway.auth.login-lifetime must be longer than 0, but is null"),
                arguments(FIFTEEN_MINUTES, Duration.ZERO, PUBLIC_PATHS, "gateway.auth.login-lifetime must be longer than 0, but is PT0S"),
                arguments(FIFTEEN_MINUTES, EIGHT_HOURS, null, NO_PUBLIC_PATH),
                arguments(FIFTEEN_MINUTES, EIGHT_HOURS, List.of(), NO_PUBLIC_PATH));
    }

    @ParameterizedTest
    @MethodSource("wrongSettings")
    void refusesWrongSettings(Duration accessTokenLifetime, Duration loginLifetime, List<String> publicPaths, String message) {
        assertThatIllegalArgumentException().isThrownBy(() -> new AuthProperties(accessTokenLifetime, loginLifetime, publicPaths)).withMessage(message);
    }
}
