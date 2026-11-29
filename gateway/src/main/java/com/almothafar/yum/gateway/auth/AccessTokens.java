package com.almothafar.yum.gateway.auth;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

// Issues a login's access token: a JWT the gateway signs, naming the user, accepted for gateway.auth.access-token-lifetime from now.
@Component
class AccessTokens {

    private final JwtEncoder encoder;

    private final Duration lifetime;

    AccessTokens(JwtEncoder encoder, AuthProperties auth) {
        this.encoder = encoder;
        this.lifetime = auth.accessTokenLifetime();
    }

    AccessToken issue(String username) {
        final Instant now = Instant.now();
        final JwtClaimsSet claims = JwtClaimsSet.builder().subject(username).issuedAt(now).expiresAt(now.plus(lifetime)).build();
        final JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return new AccessToken(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), lifetime.toSeconds());
    }

    // What a login answers: the token to send as Authorization: Bearer <accessToken>, and for how many seconds it is accepted.
    record AccessToken(String accessToken, long expiresIn) {
    }
}
