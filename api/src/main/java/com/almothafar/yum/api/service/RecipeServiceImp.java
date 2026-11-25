package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.PaginatedResultDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.joining;

@Slf4j
@Service
public class RecipeServiceImp extends AbstractSpoonacularService implements RecipeService {
    private static final String SPOONACULAR_SEARCH_RECIPE_URL = "/recipes/complexSearch";
    private static final String SPOONACULAR_RECIPE_INFO_URL = "/recipes/{id}/information";
    // The most results Spoonacular's search skips: it answers a larger offset as if it were this one.
    private static final int SPOONACULAR_MAX_OFFSET = 900;

    // So I have better naming for my service, these are different in Spoonacular, hence we need some kind of mapping for these names.
    // this will be "<MyParam, SpoonacularParam>. The page number and size are not search params: buildSearchQuery sends them as an offset and a number.
    private final Map<String, String> keyFixes = Map.ofEntries(
            new AbstractMap.SimpleEntry<>("sortBy", "sort"),
            new AbstractMap.SimpleEntry<>("sortOrder", "sortDirection"),
            new AbstractMap.SimpleEntry<>("mealType", "type")
    );

    // Spring Boot's, so the search options become Spoonacular's query with the api's Jackson settings.
    private final JsonMapper mapper;

    public RecipeServiceImp(
            RestClient.Builder restClientBuilder,
            @Value("${SPOONACULAR_API_KEY:}") String apiKey,
            JsonMapper mapper
    ) {
        super(restClientBuilder, apiKey);
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PaginatedResponse<RecipeDetailsDTO> searchForRecipes(SearchParams params, int pageNo, int pageSize) {
        log.info("Retrieving recipes from {}?{}", SPOONACULAR_SEARCH_RECIPE_URL, params);

        validateParams(params);
        validatePage(pageNo, pageSize);

        // Spoonacular has no pages: it takes the number of results to skip.
        final int offset = (pageNo - 1) * pageSize;
        final ParameterizedTypeReference<PaginatedResultDTO<RecipeDetailsDTO>> typeReference = new ParameterizedTypeReference<>() {
        };

        final PaginatedResultDTO<RecipeDetailsDTO> response = restClient.get()
                .uri(uriBuilder -> buildSearchQuery(uriBuilder.path(SPOONACULAR_SEARCH_RECIPE_URL), params, offset, pageSize))
                .retrieve()
                .body(typeReference);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve recipes");
        }

        // The page number back from the offset Spoonacular answered with.
        final int responsePageNo = response.getOffset() / pageSize + 1;
        // The page of the last result, unless Spoonacular can't skip that far. A search that found nothing still has its first page.
        final int lastPageNo = Math.clamp(Math.ceilDiv(response.getTotal(), pageSize), 1, lastReachablePageNo(pageSize));
        return new PaginatedResponse<>(response.getResult(), responsePageNo, response.getPageSize(), response.getTotal(), lastPageNo);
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
                // An id Spoonacular doesn't know is the client's mistake; Spoonacular's other errors are handled for every call.
                .onStatus(HttpStatus.NOT_FOUND::isSameCodeAs, (request, notFound) -> {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "There is no recipe with the id %d".formatted(id));
                })
                .body(typeReference);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to retrieve recipe details");
        }

        return response;
    }

    private URI buildSearchQuery(UriBuilder uriBuilder, SearchParams params, int offset, int pageSize) {
        final UriBuilder base = uriBuilder
                .queryParam("offset", offset)
                .queryParam("number", pageSize)
                .queryParam("addRecipeNutrition", true);

        // The query comes from here too, with the search options.
        final Map<String, Object> paramsMap = mapper.convertValue(params, new TypeReference<>() {
        });
        // The user's text goes in as URI variables, never into the URI template, where a brace would read as a variable of its own.
        final Map<String, Object> variables = new HashMap<>();

        paramsMap.forEach((key, value) -> {
            // Why? Check my note on "keyFixes" above.
            final String name = keyFixes.getOrDefault(key, key);
            // Spoonacular takes a list as one comma-separated value; passed as one object, it would go out as its toString(), "[a, b]".
            if (value instanceof Collection<?> values) {
                // An empty list filters nothing, so it is left out.
                if (!values.isEmpty()) {
                    // A variable per item, joined by the template's commas, so the commas go out as they are and only the items are encoded.
                    final List<?> items = new ArrayList<>(values);
                    final String placeholders = IntStream.range(0, items.size())
                            .mapToObj(index -> variable(variables, name + index, items.get(index)))
                            .collect(joining(","));
                    base.queryParam(name, placeholders);
                }
            } else if (nonNull(value)) {
                base.queryParam(name, variable(variables, name, value));
            }
        });

        return base.build(variables);
    }

    // Keeps one of the user's values as a URI variable and answers its placeholder.
    private static String variable(Map<String, Object> variables, String name, Object value) {
        variables.put(name, value);
        return "{" + name + "}";
    }

    private void validateParams(SearchParams params) {
        if (isNull(params)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing search parameters");
        }

        // A query of only spaces would have Spoonacular answer with every recipe it has.
        if (isNull(params.getQuery()) || params.getQuery().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required parameter: \"query\"");
        }

    }

    // A page Spoonacular can't skip to would come back as another page. Compared as page numbers, because the offset of a very large page
    // number overflows an int.
    private void validatePage(int pageNo, int pageSize) {
        final int lastPageNo = lastReachablePageNo(pageSize);
        if (pageNo > lastPageNo) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page number must be at most %d for a page size of %d".formatted(lastPageNo, pageSize));
        }
    }

    // The last page Spoonacular can skip to.
    private static int lastReachablePageNo(int pageSize) {
        return SPOONACULAR_MAX_OFFSET / pageSize + 1;
    }
}
