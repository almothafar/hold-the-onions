package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import java.util.Set;

public interface RecipeService {
    /**
     * Search for recipe by ingredient or name, return with full details
     *
     * @param query    any part of recipe name or ingredients, and other search options
     * @param pageNo   the page number start from 1 for the first page
     * @param pageSize the number of items per page
     * @return List of recopies that found for that query inside paginated class
     */
    PaginatedResponse<RecipeDetailsDTO> searchForRecipes(SearchParams query, int pageNo, int pageSize);

    /**
     * Recipe details such as price, calories, rating and so on
     *
     * @param id                 teh id of recipe returned from search or if you remember it already
     * @param excludeIngredients the names of ingredients to remove from the recipe before its calculated calories are counted, matched without case; empty
     *                           for none
     * @return details of recipe
     */
    RecipeDetailsDTO recipeDetails(int id, Set<String> excludeIngredients);
}
