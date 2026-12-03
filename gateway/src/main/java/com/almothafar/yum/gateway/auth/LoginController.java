package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.ClientRateLimiter;
import com.almothafar.yum.gateway.auth.AccessTokens.AccessToken;
import com.almothafar.yum.gateway.auth.AuthProperties.RateLimit;
import com.almothafar.yum.gateway.auth.RefreshTokens.RefreshToken;

import jakarta.servlet.http.HttpServletRequest;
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

import java.util.OptionalLong;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;
import static org.springframework.http.HttpHeaders.SET_COOKIE;

// Logging in, keeping a login going, and logging out. A login answers an access token, and a refresh cookie that a refresh swaps for the next access
// token and the next cookie, until the login ends. The gateway answers these itself; nothing here reaches the api. Each client may log in, and refresh,
// only so often (gateway.auth.login-rate-limit, gateway.auth.refresh-rate-limit): a login checks a password, which is slow on purpose, and a refresh
// signs an access token.
@Slf4j
@RestController
class LoginController {

    private static final String LOGIN_ENDED = "The login has ended: log in again";

    private final Users users;

    private final AccessTokens accessTokens;

    private final RefreshTokens refreshTokens;

    private final ClientRateLimiter logins;

    private final ClientRateLimiter refreshes;

    LoginController(Users users, AccessTokens accessTokens, RefreshTokens refreshTokens, AuthProperties auth) {
        this.users = users;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.logins = limiter(auth.loginRateLimit());
        this.refreshes = limiter(auth.refreshRateLimit());
    }

    private static ClientRateLimiter limiter(RateLimit limit) {
        return new ClientRateLimiter(limit.perMinute(), limit.perDay());
    }

    @PostMapping("/api/auth/login")
    ResponseEntity<AccessToken> login(@RequestBody Credentials credentials, HttpServletRequest request) {
        requireWithinLimit(logins, "login attempts", request);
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
    ResponseEntity<AccessToken> refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken, HttpServletRequest request) {
        requireWithinLimit(refreshes, "refreshes", request);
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

    // A client is the address a request comes from. The UI's nginx sends the browser's in X-Forwarded-For, which the gateway reads in place of its own
    // caller's (server.forward-headers-strategy). A request over the limit is refused before anything else: no password is checked, and no refresh
    // cookie is swapped or ended, so the browser keeps the one it has.
    private static void requireWithinLimit(ClientRateLimiter limiter, String requests, HttpServletRequest request) {
        final OptionalLong secondsToWait = limiter.tryRequest(request.getRemoteAddr());
        if (secondsToWait.isPresent()) {
            throw tooManyRequests(limiter.refusal(requests, secondsToWait.getAsLong()), secondsToWait.getAsLong());
        }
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

    private static ErrorResponseException tooManyRequests(String detail, long secondsToWait) {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, detail);
        final ErrorResponseException refused = new ErrorResponseException(HttpStatus.TOO_MANY_REQUESTS, problem, null);
        refused.getHeaders().add(RETRY_AFTER, String.valueOf(secondsToWait));
        return refused;
    }

    private static boolean isBlank(String text) {
        return isNull(text) || text.isBlank();
    }
}
