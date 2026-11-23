package com.almothafar.yum.api.controller;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

// The error page, in place of Spring Boot's error JSON. The servlet container sends here what Spring MVC's exception handling leaves: an exception nothing
// handles, such as a failed call to Spoonacular, or an error the container raises. It answers with the status alone, in the same problem-details shape as
// every other error: the exception is in the log, not in the answer.
@Hidden
@RestController
public class ProblemDetailsErrorController implements ErrorController {

    @RequestMapping("${spring.web.error.path:${error.path:/error}}")
    public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        final HttpStatus status = statusOf(request);
        final ProblemDetail problem = ProblemDetail.forStatus(status);

        // The path that failed; left unset, Spring would fill in the error page's own path.
        final Object requestUri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        if (nonNull(requestUri)) {
            problem.setInstance(URI.create(requestUri.toString()));
        }

        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    // The error page asked for directly carries no status, and answers 500 as Spring Boot's does.
    private static HttpStatus statusOf(HttpServletRequest request) {
        final HttpStatus status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code ? HttpStatus.resolve(code) : null;
        return isNull(status) ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }
}
