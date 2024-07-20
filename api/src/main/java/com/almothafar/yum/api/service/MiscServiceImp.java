package com.almothafar.yum.api.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static java.util.Objects.isNull;

@Slf4j
@Component
public class MiscServiceImp extends AbstractSpoonacularService implements MiscService {
    private static final String SPOONACULAR_JOKES_URL = "/food/jokes/random";

    public MiscServiceImp(
            RestClient.Builder restClientBuilder,
            @Value("${SPOONACULAR_API_KEY:null}") String apiKey
    ) {
        super(restClientBuilder, apiKey);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String tellMeRandomJoke() {
        log.info("Retrieving recipes from {}", SPOONACULAR_JOKES_URL);

        final ObjectNode response = restClient.get()
                .uri(SPOONACULAR_JOKES_URL)
                .retrieve()
                .body(ObjectNode.class);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve a joke! what a joke!");
        }

        return response.get("text").asText("No joke for today :(");
    }
}
