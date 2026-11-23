package com.almothafar.yum.api.controller;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static java.util.stream.Collectors.joining;

// A request parameter out of its bounds (@Positive, @Min, @Max on a controller method) answers 400 with a problem-details body naming the parameter,
// the shape spring.mvc.problemdetails.enabled gives Spring's own errors.
@RestControllerAdvice
public class CustomConstraintViolationHandler {

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleRequestValidationException(ConstraintViolationException ex) {
        final String detail = ex.getConstraintViolations().stream()
                .map(violation -> parameterName(violation) + ": " + violation.getMessage())
                .sorted()
                .collect(joining(", "));

        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
    }

    // The path is "searchForRecipes.pageNo": a client knows the parameter, not the method.
    private static String parameterName(ConstraintViolation<?> violation) {
        final String path = violation.getPropertyPath().toString();
        return path.substring(path.lastIndexOf('.') + 1);
    }
}
