package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.Recipe;
import com.almothafar.yum.api.dto.RecipeDetails;
import com.almothafar.yum.api.model.PaginatedResponse;

import org.springframework.stereotype.Service;

@Service
public interface RecipeService {
    /**
     * Search for recipe by ingredient or name
     *
     * @param query    any part of recipe name or ingredients
     * @param pageNo   the page number start from 1 for the first page
     * @param pageSize the number of items per page
     * @return List of recopies that found for that query inside paginated class
     */
    PaginatedResponse<Recipe> searchForRecipes(String query, int pageNo, int pageSize);

    /**
     * Recipe details such as price, calories, rating and so on
     *
     * @param id teh id of recipe returned from search or if you remember it already
     * @return details of recipe
     */
    RecipeDetails recipeDetails(int id);
}
