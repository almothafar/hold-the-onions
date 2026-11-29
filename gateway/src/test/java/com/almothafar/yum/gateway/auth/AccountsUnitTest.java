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
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AccountsUnitTest {

    // BCrypt hashes no more than 72 bytes of a password.
    private static final String LONGEST_PASSWORD = "p".repeat(72);

    private static final Accounts ACCOUNTS = new Accounts(new AuthProperties(
            List.of(new User("reader", "first-password"), new User("cook", "second-password"), new User("long", LONGEST_PASSWORD)),
            Duration.ofMinutes(15),
            List.of()));

    @Test
    void acceptsEachUserWithTheirOwnPassword() {
        assertThat(ACCOUNTS.accept("reader", "first-password")).isTrue();
        assertThat(ACCOUNTS.accept("cook", "second-password")).isTrue();
        assertThat(ACCOUNTS.accept("long", LONGEST_PASSWORD)).isTrue();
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
        assertThat(ACCOUNTS.accept(username, password)).isFalse();
    }
}
