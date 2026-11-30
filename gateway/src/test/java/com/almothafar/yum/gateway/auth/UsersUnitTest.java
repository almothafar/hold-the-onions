package com.almothafar.yum.gateway.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class UsersUnitTest {

    // BCrypt hashes no more than 72 bytes of a password.
    private static final String LONGEST_PASSWORD = "p".repeat(72);

    private static final Credentials READER = new Credentials("reader", "first-password");

    private static final Users USERS = new Users(new Users.Settings(List.of(
            READER,
            new Credentials("cook", "second-password"),
            new Credentials("long", LONGEST_PASSWORD))));

    private static final String NO_USER = "No user is set, so nobody could log in: set GATEWAY_AUTH_USERS_0_USERNAME and GATEWAY_AUTH_USERS_0_PASSWORD";

    @Test
    void acceptsEachUserWithTheirOwnPassword() {
        assertThat(USERS.accept(new Credentials("reader", "first-password"))).isTrue();
        assertThat(USERS.accept(new Credentials("cook", "second-password"))).isTrue();
        assertThat(USERS.accept(new Credentials("long", LONGEST_PASSWORD))).isTrue();
    }

    // A password longer than BCrypt hashes must not pass for the one it starts with.
    static Stream<Arguments> wrongCredentials() {
        return Stream.of(
                arguments("reader", "second-password"),
                arguments("reader", "first-passwor"),
                arguments("reader", "First-password"),
                arguments("Reader", "first-password"),
                arguments("nobody", "first-password"),
                arguments("long", LONGEST_PASSWORD + "p"),
                arguments("", ""));
    }

    @ParameterizedTest
    @MethodSource("wrongCredentials")
    void refusesWrongCredentials(String username, String password) {
        assertThat(USERS.accept(new Credentials(username, password))).isFalse();
    }

    // Each message names what to set, and none repeats a password.
    static Stream<Arguments> wrongSettings() {
        return Stream.of(
                arguments(null, NO_USER),
                arguments(List.of(), NO_USER),
                arguments(List.of(READER, new Credentials(null, "test-password-1")), "User 1 has no username: set GATEWAY_AUTH_USERS_1_USERNAME"),
                arguments(List.of(new Credentials(" ", "test-password-1")), "User 0 has no username: set GATEWAY_AUTH_USERS_0_USERNAME"),
                arguments(List.of(new Credentials("reader", null)), "User reader has no password: set GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(new Credentials("reader", "")), "User reader has no password: set GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(new Credentials("reader", "é".repeat(37))),
                        "User reader has a password longer than 72 bytes, more than can be checked: shorten GATEWAY_AUTH_USERS_0_PASSWORD"),
                arguments(List.of(READER, new Credentials("reader", "test-password-2")), "User reader is set more than once"));
    }

    @ParameterizedTest
    @MethodSource("wrongSettings")
    void refusesWrongSettings(List<Credentials> users, String message) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Users.Settings(users)).withMessage(message);
    }

    // 36 letters é are 72 bytes in UTF-8, as much as a password may have; 37 are too many above.
    @Test
    void takesAPasswordOf72Bytes() {
        final Credentials user = new Credentials("reader", "é".repeat(36));

        assertThat(new Users(new Users.Settings(List.of(user))).accept(user)).isTrue();
    }

    @Test
    void printsTheUsersWithoutTheirPasswords() {
        assertThat(new Users.Settings(List.of(READER)).toString()).contains("reader").doesNotContain("first-password");
    }
}
