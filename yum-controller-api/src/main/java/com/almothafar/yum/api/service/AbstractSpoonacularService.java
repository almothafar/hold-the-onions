package com.almothafar.yum.api.service;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

public abstract class AbstractSpoonacularService {
    protected static final String SPOONACULAR_BASE_URL = "https://api.spoonacular.com";
    protected static final String SPOONACULAR_AUTH_HEADER = "x-api-key";

    protected final RestClient restClient;

    public AbstractSpoonacularService(
            RestClient.Builder restClientBuilder,
            String apiKey
    ) {
        this.restClient = restClientBuilder.baseUrl(SPOONACULAR_BASE_URL).defaultHeaders(headers -> {
            headers.set(SPOONACULAR_AUTH_HEADER, apiKey);
            headers.set(HttpHeaders.ACCEPT_CHARSET, "UTF-8");
        }).build();
    }
}
