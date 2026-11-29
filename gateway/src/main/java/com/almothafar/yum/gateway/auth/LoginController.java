package com.almothafar.yum.gateway.auth;

import com.almothafar.yum.gateway.auth.AccessTokens.AccessToken;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static java.util.Objects.isNull;

// Logging in: a username and password in, an access token out. The gateway answers this itself; nothing here reaches the api.
@Slf4j
@RestController
class LoginController {

    private final Accounts accounts;

    private final AccessTokens tokens;

    LoginController(Accounts accounts, AccessTokens tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/api/auth/login")
    AccessToken login(@RequestBody Credentials credentials) {
        if (isBlank(credentials.username()) || isBlank(credentials.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A login needs a username and a password");
        }
        // The same answer whether the username or the password is wrong, so that it tells nothing about which usernames exist. The username isn't
        // logged: it is whatever the client sent.
        if (!accounts.accept(credentials.username(), credentials.password())) {
            log.info("Refused a login with a wrong username or password");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password");
        }
        log.info("{} logged in", credentials.username());
        return tokens.issue(credentials.username());
    }

    private static boolean isBlank(String text) {
        return isNull(text) || text.isBlank();
    }

    // toString leaves the password out, so that nothing that prints a request body prints it.
    record Credentials(String username, String password) {

        @Override
        public String toString() {
            return "Credentials[username=" + username + "]";
        }
    }
}
