package com.almothafar.yum.gateway.auth;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;

import static org.springframework.security.config.Customizer.withDefaults;

// Who may log in, which requests need a login, and how the gateway signs and checks access tokens. Every path needs a valid access token except
// gateway.auth.public-paths, so a route added to application.yaml is closed until it is opened there.
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    // Made at every start and kept only in memory: nothing outside the gateway checks its tokens, so no key needs configuring. A restart ends every
    // login, and the gateway runs as one instance.
    private final KeyPair keys = newRsaKeyPair();

    private static KeyPair newRsaKeyPair() {
        try {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Every Java runtime has RSA", ex);
        }
    }

    // Bound here rather than into AuthProperties, so that once Users has hashed the passwords, no bean holds them. A wrong user fails the start the
    // way any wrong setting does.
    @Bean
    Users users(Environment environment) {
        return new Users(Binder.get(environment).bindOrCreate("gateway.auth", Users.Settings.class));
    }

    @Bean
    RefreshTokens refreshTokens(AuthProperties auth) {
        return new RefreshTokens(auth.loginLifetime(), InstantSource.system());
    }

    @Bean
    AccessTokens accessTokens(JwtEncoder encoder, AuthProperties auth) {
        return new AccessTokens(encoder, auth.accessTokenLifetime());
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return NimbusJwtEncoder.withKeyPair((RSAPublicKey) keys.getPublic(), (RSAPrivateKey) keys.getPrivate()).build();
    }

    // Accepts only RS256 signed with the key above, and checks the expiry with no clock skew: the gateway signs and checks by the same clock, and an
    // access token is meant to stop when its login does.
    @Bean
    JwtDecoder jwtDecoder() {
        final NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keys.getPublic()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(new JwtTimestampValidator(Duration.ZERO))));
        return decoder;
    }

    // CSRF has nothing to forge: the access token travels in the Authorization header, which another site can't set, and the refresh cookie is
    // SameSite=Strict, so no request another site starts carries it. There is no session to keep either. An error page is open, so that a public path
    // that fails shows its error rather than a 401.
    // Spring Security describes the gateway at /.well-known/oauth-protected-resource (RFC 9728), which a 401's challenge points to. By default it says
    // tokens are bound to a client certificate, and these aren't.
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthProperties auth, JsonMapper mapper) {
        final RequestMatcher publicPaths = new OrRequestMatcher(auth.publicPaths().stream().map(PathPatternRequestMatcher::pathPattern).toList());
        // A public path doesn't read the Authorization header, so a token that has expired, or was never valid, stops nothing that is open to anyone:
        // a new login least of all.
        final BearerTokenResolver headerTokens = new DefaultBearerTokenResolver();
        final BearerTokenResolver tokens = request -> publicPaths.matches(request) ? null : headerTokens.resolve(request);
        final ProblemDetailsEntryPoint entryPoint = new ProblemDetailsEntryPoint(mapper);
        return http.authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(publicPaths)
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(server -> server.bearerTokenResolver(tokens)
                        .jwt(withDefaults())
                        .authenticationEntryPoint(entryPoint)
                        .protectedResourceMetadata(metadata -> metadata
                                .protectedResourceMetadataCustomizer(about -> about.tlsClientCertificateBoundAccessTokens(false))))
                .exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }
}
