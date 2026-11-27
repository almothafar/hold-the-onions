package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.client.SpoonacularClient.RecipePage;
import com.almothafar.yum.api.dto.IngredientDTO;
import com.almothafar.yum.api.dto.NutritionDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import static java.util.Objects.isNull;
import static java.util.stream.Collectors.toSet;

@Slf4j
@Service
public class RecipeServiceImp implements RecipeService {
    private final SpoonacularClient spoonacular;

    public RecipeServiceImp(SpoonacularClient spoonacular) {
        this.spoonacular = spoonacular;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PaginatedResponse<RecipeDetailsDTO> searchForRecipes(SearchParams params, int pageNo, int pageSize) {
        validateParams(params);
        final int lastReachablePageNo = spoonacular.lastReachablePageNo(pageSize);
        validatePage(pageNo, pageSize, lastReachablePageNo);

        final RecipePage page = spoonacular.searchRecipes(params, pageNo, pageSize);

        // The page of the last result, unless Spoonacular can't skip that far. A search that found nothing still has its first page.
        final int lastPageNo = Math.clamp(Math.ceilDiv(page.total(), pageSize), 1, lastReachablePageNo);
        return new PaginatedResponse<>(page.recipes(), page.pageNo(), page.pageSize(), page.total(), lastPageNo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RecipeDetailsDTO recipeDetails(int id, Set<String> excludeIngredients) {
        final RecipeDetailsDTO recipeDetails = spoonacular.recipeDetails(id);

        // Calculated calories follow: the recipe works them out from the ingredients left.
        if (!excludeIngredients.isEmpty()) {
            removeExcludedIngredients(recipeDetails, excludeIngredients);
        }

        return recipeDetails;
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

    private static void removeExcludedIngredients(RecipeDetailsDTO recipeDetails, Set<String> excludeIngredients) {
        log.info("Excluding ingredients {} from: {}:{}", excludeIngredients, recipeDetails.getId(), recipeDetails.getTitle());

        final NutritionDTO nutrition = recipeDetails.getNutrition();
        // A recipe without nutrition data, or without its ingredient list, has nothing to exclude. Leaving it as it is keeps calculated calories unknown
        // rather than 0.
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return;
        }

        // Lowercased in Locale.ROOT: the server's own locale could be Turkish, which turns I into a dotless ı and misses the match.
        final Set<String> excludedNames = excludeIngredients.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(toSet());

        // An ingredient without a name can't match an excluded one, so it stays.
        final List<IngredientDTO> filteredIngredients = nutrition.getIngredients().stream()
                .filter(ingredient -> isNull(ingredient.getName()) || !excludedNames.contains(ingredient.getName().toLowerCase(Locale.ROOT)))
                .toList();
        nutrition.setIngredients(filteredIngredients);
    }

    // A page Spoonacular can't skip to would come back as another page, and the offset of a very large page number would overflow an int.
    private static void validatePage(int pageNo, int pageSize, int lastReachablePageNo) {
        if (pageNo > lastReachablePageNo) {
            final String reason = "Page number must be at most %d for a page size of %d".formatted(lastReachablePageNo, pageSize);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
        }
    }
}
