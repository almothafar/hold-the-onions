package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.AccessTokens.AccessToken;
import com.almothafar.yum.gateway.auth.RefreshTokens.RefreshToken;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static org.springframework.http.HttpHeaders.SET_COOKIE;

// Logging in, keeping a login going, and logging out. A login answers an access token, and a refresh cookie that a refresh swaps for the next access
// token and the next cookie, until the login ends. The gateway answers these itself; nothing here reaches the api.
@Slf4j
@RestController
class LoginController {

    private final Users users;

    private final AccessTokens accessTokens;

    private final RefreshTokens refreshTokens;

    LoginController(Users users, AccessTokens accessTokens, RefreshTokens refreshTokens) {
        this.users = users;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
    }

    @PostMapping("/api/auth/login")
    ResponseEntity<AccessToken> login(@RequestBody Credentials credentials) {
        if (isBlank(credentials.username()) || isBlank(credentials.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A login needs a username and a password");
        }
        // The same answer whether the username or the password is wrong, so that it tells nothing about which usernames exist. The username isn't
        // logged: it is whatever the client sent.
        if (!users.accept(credentials)) {
            log.info("Refused a login with a wrong username or password");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password");
        }
        log.info("{} logged in", credentials.username());
        return answer(refreshTokens.start(credentials.username()));
    }

    @PostMapping("/api/auth/refresh")
    ResponseEntity<AccessToken> refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        final RefreshToken next = Optional.ofNullable(refreshToken).flatMap(refreshTokens::swap).orElseThrow(LoginController::loginEnded);
        return answer(next);
    }

    // Logged out whether or not the cookie still held a login.
    @PostMapping("/api/auth/logout")
    ResponseEntity<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        if (nonNull(refreshToken)) {
            refreshTokens.end(refreshToken);
        }
        return ResponseEntity.noContent().header(SET_COOKIE, RefreshCookie.cleared()).build();
    }

    private ResponseEntity<AccessToken> answer(RefreshToken refreshToken) {
        return ResponseEntity.ok().header(SET_COOKIE, RefreshCookie.of(refreshToken)).body(accessTokens.issue(refreshToken.username()));
    }

    // The browser forgets the cookie as well, since no refresh would take it again.
    private static ErrorResponseException loginEnded() {
        log.info("Refused a refresh: the login has ended");
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "The login has ended: log in again");
        final ErrorResponseException ended = new ErrorResponseException(HttpStatus.UNAUTHORIZED, problem, null);
        ended.getHeaders().add(SET_COOKIE, RefreshCookie.cleared());
        return ended;
    }

    private static boolean isBlank(String text) {
        return isNull(text) || text.isBlank();
    }
}
