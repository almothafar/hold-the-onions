package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.PaginatedResultDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriBuilder;

import java.net.URI;
import java.util.AbstractMap;
import java.util.Map;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

@Slf4j
@Component
public class RecipeServiceImp extends AbstractSpoonacularService implements RecipeService {
    private static final String SPOONACULAR_SEARCH_RECIPE_URL = "/recipes/complexSearch";
    private static final String SPOONACULAR_RECIPE_INFO_URL = "/recipes/{id}/information";

    private final ObjectMapper mapper = new ObjectMapper();

    // So I have better naming for my service, these are different in Spoonacular, hence we need some kind of mapping for these names.
    // this will be "<MyParam, SpoonacularParam>
    private final Map<String, String> keyFixes = Map.ofEntries(
            new AbstractMap.SimpleEntry<>("pageNo", "offset"),
            new AbstractMap.SimpleEntry<>("pageSize", "number"),
            new AbstractMap.SimpleEntry<>("sortBy", "sort"),
            new AbstractMap.SimpleEntry<>("sortOrder", "sortDirection"),
            new AbstractMap.SimpleEntry<>("mealType", "type")
    );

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
    public PaginatedResponse<RecipeDetailsDTO> searchForRecipes(SearchParams params, int pageNo, int pageSize) {
        final int offset = pageNo - 1; // Spoonacular start from 0 for the first page, when we start from 1
        log.info("Retrieving recipes from {}?{}", SPOONACULAR_SEARCH_RECIPE_URL, params);

        validateParams(params);

        final ParameterizedTypeReference<PaginatedResultDTO<RecipeDetailsDTO>> typeReference = new ParameterizedTypeReference<>() {
        };

        final PaginatedResultDTO<RecipeDetailsDTO> response = restClient.get()
                .uri(uriBuilder -> buildSearchQuery(uriBuilder.path(SPOONACULAR_SEARCH_RECIPE_URL), params, offset, pageSize))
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
    public RecipeDetailsDTO recipeDetails(int id) {
        log.info("Retrieving recipe information for ID {} from {}", id, SPOONACULAR_RECIPE_INFO_URL);
        final ParameterizedTypeReference<RecipeDetailsDTO> typeReference = new ParameterizedTypeReference<>() {
        };

        final RecipeDetailsDTO response = restClient.get().uri(uriBuilder ->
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

    private URI buildSearchQuery(UriBuilder uriBuilder, SearchParams params, int offset, int pageSize) {
        final UriBuilder base = uriBuilder
                .queryParam("query", params.getQuery())
                .queryParam("offset", offset)
                .queryParam("number", pageSize)
                .queryParam("addRecipeNutrition", true);

        final Map<String, Object> paramsMap = mapper.convertValue(params, new TypeReference<>() {
        });

        paramsMap.forEach((key, value) -> {
            if (nonNull(value)) {
                // Why? Check my note on "keyFixes" above.
                base.queryParam(keyFixes.getOrDefault(key, key), value);
            }
        });

        return base.build();
    }

    private void validateParams(SearchParams params) {
        if (isNull(params)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing search parameters");
        }

        if (isNull(params.getQuery()) || params.getQuery().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required parameter: \"query\"");
        }

    }
}
