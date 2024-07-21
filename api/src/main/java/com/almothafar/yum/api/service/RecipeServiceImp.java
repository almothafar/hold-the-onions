package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.PaginatedResult;
import com.almothafar.yum.api.dto.RecipeDetails;
import com.almothafar.yum.api.model.PaginatedResponse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static java.util.Objects.isNull;

@Slf4j
@Component
public class RecipeServiceImp extends AbstractSpoonacularService implements RecipeService {
    private static final String SPOONACULAR_RECIPE_URL = "/recipes/complexSearch";
    private static final String SPOONACULAR_RECIPE_INFO_URL = "/recipes/{id}/information";

    public RecipeServiceImp(
            RestClient.Builder restClientBuilder,
            @Value("${SPOONACULAR_API_KEY:null}") String apiKey
    ) {
        super(restClientBuilder, apiKey);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PaginatedResponse<RecipeDetails> searchForRecipes(String query, int pageNo, int pageSize) {
        final int offset = pageNo - 1;
        log.info("Retrieving recipes from {}?query={}&offset={}&number={}", SPOONACULAR_RECIPE_URL, query, offset, pageSize);
        final ParameterizedTypeReference<PaginatedResult<RecipeDetails>> typeReference = new ParameterizedTypeReference<>() {
        };

        final PaginatedResult<RecipeDetails> response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(SPOONACULAR_RECIPE_URL)
                        .queryParam("query", query)
                        .queryParam("offset", offset) // Spoonacular start from 0 for the first page, when we start from 1
                        .queryParam("number", pageSize)
                        .queryParam("addRecipeNutrition", true)
                        .build())
                .retrieve()
                .body(typeReference);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve recipes");
        }

        int fixedPageNo = response.getPageNo() + 1; // Spoonacular start from 0 for the first page, but I want to start from 1
        return new PaginatedResponse<>(response.getResult(), fixedPageNo, response.getPageSize(), response.getTotal());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RecipeDetails recipeDetails(int id) {
        log.info("Retrieving recipe information for ID {} from {}", id, SPOONACULAR_RECIPE_URL);
        final ParameterizedTypeReference<RecipeDetails> typeReference = new ParameterizedTypeReference<>() {
        };

        final RecipeDetails response = restClient.get().uri(uriBuilder ->
                        uriBuilder.path(SPOONACULAR_RECIPE_INFO_URL)
                                .queryParam("includeNutrition", true)
                                .queryParam("addWinePairing", false)
                                .build(id))
                .retrieve()
                .body(typeReference);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve recipe details");
        }

        return response;
    }
}
