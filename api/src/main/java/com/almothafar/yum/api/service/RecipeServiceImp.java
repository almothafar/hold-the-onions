package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.client.SpoonacularClient.RecipePage;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static java.util.Objects.isNull;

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
    public RecipeDetailsDTO recipeDetails(int id) {
        return spoonacular.recipeInformation(id);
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
    private static void validatePage(int pageNo, int pageSize, int lastReachablePageNo) {
        if (pageNo > lastReachablePageNo) {
            final String reason = "Page number must be at most %d for a page size of %d".formatted(lastReachablePageNo, pageSize);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
        }
    }
}
