package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.dto.IngredientDTO;
import com.almothafar.yum.api.dto.NutritionDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;
import com.almothafar.yum.api.service.RecipeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.toSet;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

@RestController
@RequestMapping("/recipes")
@Slf4j
@Validated
@SecurityScheme(name = "BearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT", in = SecuritySchemeIn.HEADER)
@SecurityRequirement(name = "BearerAuth")
// Declaring any response here stops springdoc inferring the 200 from each method, so it is declared too.
@ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
@SpoonacularFailureResponses
@ApiResponse(responseCode = "500", description = "Internal Server Error",
        content = @Content(mediaType = APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
public class RecipeController {
    private final RecipeService recipeService;
    // Spring Boot's, so the search options are read with the api's Jackson settings.
    private final JsonMapper mapper;
    // I could use SearchParams.class.getDeclaredFields(), or Jackson but this is just a showcase, or maybe better to control :)
    private final Set<String> allowedParams;
    private final boolean strictParams;

    @Autowired
    public RecipeController(
            RecipeService recipeService,
            JsonMapper mapper,
            @Value("${api.recipe.search.allowedParams}") String[] allowedParams,
            @Value("${api.recipe.search.strictParams}") boolean strictParams
    ) {
        this.recipeService = recipeService;
        this.mapper = mapper;
        this.allowedParams = new TreeSet<>(Set.of(allowedParams));
        this.strictParams = strictParams;
    }

    @GetMapping(produces = APPLICATION_JSON_VALUE)
    @Operation(summary = "Search for recipes by a name, getting back some recipes that contains that ingredient or name on it")
    public PaginatedResponse<RecipeDetailsDTO> searchForRecipes(
            @RequestParam String query,
            @RequestParam(required = false, defaultValue = "1") @Positive(message = "Page number must be greater than 0") int pageNo,
            @RequestParam(required = false, defaultValue = "10") @Min(value = 5) @Max(value = 50) int pageSize,
            @RequestParam(required = false) Map<String, String> options) {

        log.trace("searchForRecipes sent with query: {}, pageNo: {}, pageSize: {}", query, pageNo, pageSize);

        final SearchParams searchOptions = getSearchOptions(options, strictParams);

        return recipeService.searchForRecipes(searchOptions, pageNo, pageSize);
    }

    @GetMapping(value = "/{id}", produces = APPLICATION_JSON_VALUE)
    @Operation(summary = "Get specific recipe details")
    @ApiResponse(responseCode = "404", description = "Not Found: Spoonacular has no recipe with this id",
            content = @Content(mediaType = APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    public RecipeDetailsDTO retrieveRecipeDetails(@PathVariable int id, @RequestParam(required = false) Set<String> excludeIngredients) {
        final RecipeDetailsDTO recipeDetails = recipeService.recipeDetails(id);

        if (nonNull(excludeIngredients) && !excludeIngredients.isEmpty()) {
            return getFilteredRecipeDetails(recipeDetails, excludeIngredients);
        }

        return recipeDetails;
    }

    /**
     * To get extra Search Options as a model
     *
     * @param options extra query params to validate and add to model
     * @param strict  true will cause an exception if there is any unknown param found, and will not allow the process to continue, false any unknown params will be ignored
     * @return SearchModel instance with all valid params
     */
    private SearchParams getSearchOptions(Map<String, String> options, boolean strict) {
        if (isNull(options)) {
            throw new IllegalArgumentException("options cannot be null, strange, this should never happen"); // Yup, because query is mandatory and will be one of these at this point
        }

        final Set<String> defaultParams = Set.of("query", "pageNo", "pageSize", "sortOrder", "sortBy");

        final Set<String> unknownParams = options.keySet().stream()
                .filter(param -> !defaultParams.contains(param))
                .filter(param -> !allowedParams.contains(param))
                .collect(toSet());

        if (!unknownParams.isEmpty()) {
            log.warn("Invalid or not allowed search parameters sent by a user: {}, while allowed params are {}", unknownParams, allowedParams);
            if (strict) {
                final String reason = "Invalid or not allowed search parameters: " + unknownParams + ", Allowed Params: " + allowedParams;
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
            }
        }

        return getSearchOptions(options);
    }

    private SearchParams getSearchOptions(Map<String, String> options) {
        try {
            return mapper.convertValue(options, SearchParams.class);
        } catch (IllegalArgumentException | JacksonException ex) { // Jackson 3 throws JacksonException for bad values instead of wrapping it
            log.error("Can't parse search parameters: {}", options, ex);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Parameter values");
        }
    }

    private RecipeDetailsDTO getFilteredRecipeDetails(RecipeDetailsDTO recipeDetails, Set<String> excludeIngredients) {
        log.info("Excluding ingredients {} from: {}:{}", excludeIngredients, recipeDetails.getId(), recipeDetails.getTitle());

        final NutritionDTO nutrition = recipeDetails.getNutrition();
        // A recipe without nutrition data, or without its ingredient list, has nothing to exclude. Leaving it as it is keeps calculated calories unknown
        // rather than 0.
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return recipeDetails;
        }

        final Set<String> normalizedExcludeList = excludeIngredients.stream().map(String::toLowerCase).collect(toSet());

        // An ingredient without a name can't match an excluded one, so it stays.
        final List<IngredientDTO> filteredIngredients = nutrition.getIngredients().stream().parallel()
                .filter(ingredient -> isNull(ingredient.getName()) || !normalizedExcludeList.contains(ingredient.getName().toLowerCase()))
                .toList();
        nutrition.setIngredients(filteredIngredients);

        return recipeDetails;
    }
}
