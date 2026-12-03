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

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static org.springframework.http.HttpHeaders.SET_COOKIE;

// Logging in, keeping a login going, and logging out. A login answers an access token, and a refresh cookie that a refresh swaps for the next access
// token and the next cookie, until the login ends. The gateway answers these itself; nothing here reaches the api.
@Slf4j
@RestController
class LoginController {

    private static final String LOGIN_ENDED = "The login has ended: log in again";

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

    // Without a cookie there is no login to end, and nothing for the browser to forget.
    @PostMapping("/api/auth/refresh")
    ResponseEntity<AccessToken> refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        if (isNull(refreshToken)) {
            log.debug("Refused a refresh without a refresh cookie");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOGIN_ENDED);
        }
        return answer(refreshTokens.swap(refreshToken).orElseThrow(LoginController::loginEnded));
    }

    // Logged out whether or not the cookie still held a login.
    @PostMapping("/api/auth/logout")
    ResponseEntity<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        if (nonNull(refreshToken)) {
            refreshTokens.end(refreshToken);
        }
        return ResponseEntity.noContent().header(SET_COOKIE, RefreshCookie.cleared()).build();
    }

    // The access token lasts no longer than the login.
    private ResponseEntity<AccessToken> answer(RefreshToken refreshToken) {
        final AccessToken accessToken = accessTokens.issue(refreshToken.username(), refreshToken.lifetime());
        return ResponseEntity.ok().header(SET_COOKIE, RefreshCookie.of(refreshToken)).body(accessToken);
    }

    // The browser forgets the cookie as well, since no refresh would take it again. Only when a cookie was sent: a refusal reaches the browser after
    // whatever else it was answered meanwhile, so clearing it for a request without one could clear the cookie of a login made in another tab.
    // An ErrorResponseException rather than a ResponseStatusException, whose headers are empty and can't be added to.
    private static ErrorResponseException loginEnded() {
        log.info("Refused a refresh cookie whose login is over, or never was");
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, LOGIN_ENDED);
        final ErrorResponseException ended = new ErrorResponseException(HttpStatus.UNAUTHORIZED, problem, null);
        ended.getHeaders().add(SET_COOKIE, RefreshCookie.cleared());
        return ended;
    }

    private static boolean isBlank(String text) {
        return isNull(text) || text.isBlank();
    }
}
