package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.RefreshTokens.RefreshToken;

import org.springframework.http.ResponseCookie;

import java.time.Duration;

// The cookie a refresh token travels in: sent back only to the gateway's own /api/auth paths, over HTTPS, never readable by scripts, and never sent
// along with a request another site starts. It lasts as long as its login may go on.
final class RefreshCookie {

    static final String NAME = "refresh_token";

    private static final String PATH = "/api/auth";

    private RefreshCookie() {
    }

    // A Set-Cookie value.
    static String of(RefreshToken token) {
        return cookie(token.value(), token.lifetime());
    }

    // A Set-Cookie value that has the browser forget the cookie.
    static String cleared() {
        return cookie("", Duration.ZERO);
    }

    private static String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(true).sameSite("Strict").path(PATH).maxAge(maxAge).build().toString();
    }
}
