package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.AccessTokens.AccessToken;
import com.almothafar.yum.gateway.auth.AuthProperties.RateLimit;
import com.almothafar.yum.gateway.common.TestTokens;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

// Signed with a key of the gateway's kind, and read back the way the gateway checks its tokens.
class AccessTokensUnitTest {

    private static final KeyPair KEYS = TestTokens.newRsaKeyPair();

    private final AccessTokens accessTokens = new AccessTokens(
            NimbusJwtEncoder.withKeyPair((RSAPublicKey) KEYS.getPublic(), (RSAPrivateKey) KEYS.getPrivate()).build(),
            new AuthProperties(
                    Duration.ofMinutes(15),
                    Duration.ofHours(8),
                    new RateLimit(5, 30),
                    new RateLimit(10, 500),
                    List.of("/api/auth/**")));

    private final JwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEYS.getPublic()).build();

    static Stream<Arguments> loginsLeft() {
        return Stream.of(
                arguments(Duration.ofHours(8), Duration.ofMinutes(15)),
                arguments(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                arguments(Duration.ofMinutes(5), Duration.ofMinutes(5)));
    }

    // A login's last access token stops when the login does, rather than up to an access token's lifetime later.
    @ParameterizedTest
    @MethodSource("loginsLeft")
    void acceptsATokenForItsLifetimeOrUntilTheLoginEnds(Duration loginLeft, Duration accepted) {
        final AccessToken token = accessTokens.issue("reader", loginLeft);

        final Jwt jwt = decoder.decode(token.accessToken());
        assertThat(jwt.getSubject()).isEqualTo("reader");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(accepted);
        assertThat(token.expiresIn()).isEqualTo(accepted.toSeconds());
    }
}
