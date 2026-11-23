package com.almothafar.yum.api.service;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Reports a missing key the way Spring Boot reports a bad setting, rather than as a stack trace that names it after a hundred lines.
 * Registered in {@code META-INF/spring.factories}.
 */
class MissingSpoonacularKeyFailureAnalyzer extends AbstractFailureAnalyzer<MissingSpoonacularKeyException> {
    private static final String ACTION = "Set SPOONACULAR_API_KEY to the key in your Spoonacular console: https://spoonacular.com/food-api/console#Profile";

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, MissingSpoonacularKeyException cause) {
        return new FailureAnalysis(cause.getMessage() + ".", ACTION, cause);
    }
}
