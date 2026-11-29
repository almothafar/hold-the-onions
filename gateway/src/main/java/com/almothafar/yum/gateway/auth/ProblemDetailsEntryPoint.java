package com.almothafar.yum.gateway.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

// What a request that needs a login gets without a valid access token: Spring Security's answer for a bearer token (401, and a WWW-Authenticate
// challenge that names the token's error when it has one), with a problem-details body like the api's errors.
final class ProblemDetailsEntryPoint implements AuthenticationEntryPoint {

    private static final String NO_TOKEN = "Log in first: this path needs an access token";

    private static final String BAD_TOKEN = "The access token is not valid, or has expired: log in again";

    private final AuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();

    private final JsonMapper mapper;

    ProblemDetailsEntryPoint(JsonMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException failure) throws IOException, ServletException {
        bearer.commence(request, response, failure);
        // A token that was sent but failed fails as an OAuth2AuthenticationException; a request without one is only anonymous.
        final String detail = failure instanceof OAuth2AuthenticationException ? BAD_TOKEN : NO_TOKEN;
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(response.getStatus()), detail));
    }
}
