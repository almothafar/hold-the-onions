package com.almothafar.yum.api.client;

/**
 * The api has no Spoonacular key, so it doesn't start. {@link MissingSpoonacularKeyFailureAnalyzer} reports it.
 */
public class MissingSpoonacularKeyException extends IllegalStateException {
    public MissingSpoonacularKeyException() {
        super("SPOONACULAR_API_KEY is not set: the api needs a Spoonacular key");
    }
}
