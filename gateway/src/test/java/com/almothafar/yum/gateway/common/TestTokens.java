package com.almothafar.yum.gateway.common;

import org.springframework.security.oauth2.jose.jws.JwsAlgorithm;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;

import static com.almothafar.yum.gateway.common.TestLogin.USERNAME;

// Access tokens no login answers with: ones the gateway signed, for a subject of the test's choosing or long expired, and ones signed by someone else.
// The gateway's own come from its JwtEncoder bean. Each is accepted for 15 minutes from when it was issued, as a login's is.
public final class TestTokens {

    private static final Duration LIFETIME = Duration.ofMinutes(15);

    private TestTokens() {
    }

    public static String signedFor(JwtEncoder gateway, String subject) {
        return sign(gateway, SignatureAlgorithm.RS256, subject, Instant.now());
    }

    // Issued 17 minutes ago, so it expired two minutes ago.
    public static String expired(JwtEncoder gateway) {
        return sign(gateway, SignatureAlgorithm.RS256, USERNAME, Instant.now().minus(Duration.ofMinutes(17)));
    }

    // Expired five seconds ago, which the minute of clock skew Spring Security allows by default would still accept.
    public static String justExpired(JwtEncoder gateway) {
        return sign(gateway, SignatureAlgorithm.RS256, USERNAME, Instant.now().minus(LIFETIME).minusSeconds(5));
    }

    // RS256, as the gateway signs, with a key that isn't the gateway's.
    public static String signedWithAnotherKey() {
        final KeyPair keys = newRsaKeyPair();
        final JwtEncoder other = NimbusJwtEncoder.withKeyPair((RSAPublicKey) keys.getPublic(), (RSAPrivateKey) keys.getPrivate()).build();
        return sign(other, SignatureAlgorithm.RS256, USERNAME, Instant.now());
    }

    // HS256, a secret shared between who signs and who checks, as the JWT in #23's comment is signed.
    public static String signedWithASharedSecret() {
        final byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        return sign(NimbusJwtEncoder.withSecretKey(new SecretKeySpec(secret, "HmacSHA256")).build(), MacAlgorithm.HS256, USERNAME, Instant.now());
    }

    private static String sign(JwtEncoder encoder, JwsAlgorithm algorithm, String subject, Instant issuedAt) {
        final JwtClaimsSet claims = JwtClaimsSet.builder().subject(subject).issuedAt(issuedAt).expiresAt(issuedAt.plus(LIFETIME)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(algorithm).build(), claims)).getTokenValue();
    }

    public static KeyPair newRsaKeyPair() {
        try {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Every Java runtime has RSA", ex);
        }
    }
}
