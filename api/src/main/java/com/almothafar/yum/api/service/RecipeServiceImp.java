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
import java.util.Set;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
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
        if (nonNull(page.recipes())) {
            page.recipes().forEach(CalorieCounter::count);
        }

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

        if (!excludeIngredients.isEmpty()) {
            excludeIngredients(recipeDetails, excludeIngredients);
        }

        // After the exclusion, so calculated calories count only the ingredients left.
        return CalorieCounter.count(recipeDetails);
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

    private static void excludeIngredients(RecipeDetailsDTO recipeDetails, Set<String> excludeIngredients) {
        log.info("Excluding ingredients {} from: {}:{}", excludeIngredients, recipeDetails.getId(), recipeDetails.getTitle());

        final NutritionDTO nutrition = recipeDetails.getNutrition();
        // A recipe without nutrition data, or without its ingredient list, has nothing to exclude. Leaving it as it is keeps calculated calories unknown
        // rather than 0.
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return;
        }

        final Set<String> normalizedExcludeList = excludeIngredients.stream().map(String::toLowerCase).collect(toSet());

        // An ingredient without a name can't match an excluded one, so it stays.
        final List<IngredientDTO> filteredIngredients = nutrition.getIngredients().stream()
                .filter(ingredient -> isNull(ingredient.getName()) || !normalizedExcludeList.contains(ingredient.getName().toLowerCase()))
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
