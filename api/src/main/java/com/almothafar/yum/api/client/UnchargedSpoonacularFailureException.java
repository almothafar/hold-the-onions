package com.almothafar.yum.api.client;

import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

/**
 * Spoonacular answered a call with an error and charged no quota for it: the answer doesn't say what the call cost, in {@code X-API-Quota-Request}. Its
 * status and reason are ours, as for any of Spoonacular's failures.
 */
public class UnchargedSpoonacularFailureException extends ResponseStatusException {
    public UnchargedSpoonacularFailureException(HttpStatusCode status, String reason) {
        super(status, reason);
    }
}
