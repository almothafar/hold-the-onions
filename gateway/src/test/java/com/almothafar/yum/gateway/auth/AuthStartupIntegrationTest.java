package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.GatewayApplication;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

// The gateway doesn't start when nobody could log in, and says why the way Boot reports a wrong setting, without printing a password. Arguments
// stand in for the environment: both outrank the test user in config/application.yaml.
@ExtendWith(OutputCaptureExtension.class)
class AuthStartupIntegrationTest {

    @Test
    void doesNotStartWithoutAUser(CapturedOutput output) {
        assertThatException().isThrownBy(() -> SpringApplication.run(GatewayApplication.class, "--server.port=0", "--gateway.auth.users="));

        assertThat(output)
                .contains("APPLICATION FAILED TO START")
                .contains("No user is set, so nobody could log in: set GATEWAY_AUTH_USERS_0_USERNAME and GATEWAY_AUTH_USERS_0_PASSWORD");
    }

    @Test
    void doesNotPrintPasswordsWhenAUserIsWrong(CapturedOutput output) {
        assertThatException().isThrownBy(() -> SpringApplication.run(
                GatewayApplication.class,
                "--server.port=0",
                "--gateway.auth.users[0].username=reader",
                "--gateway.auth.users[0].password=test-password-one",
                "--gateway.auth.users[1].username=reader",
                "--gateway.auth.users[1].password=test-password-two"));

        assertThat(output).contains("User reader is set more than once").doesNotContain("test-password-one").doesNotContain("test-password-two");
    }
}
