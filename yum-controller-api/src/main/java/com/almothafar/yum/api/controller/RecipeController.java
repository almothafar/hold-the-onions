package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.dto.Recipe;
import com.almothafar.yum.api.dto.RecipeDetails;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.service.RecipeService;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/recipes")
@Slf4j
@Validated
public class RecipeController {

    private final RecipeService recipeService;

    @Autowired
    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @GetMapping
    @Operation(summary = "Search for recipes by a name, getting back some recipes that contains that ingredient or name on it")
    public PaginatedResponse<Recipe> searchForRecipes(
            @RequestParam String query,
            @RequestParam(required = false, defaultValue = "1") @Positive(message = "Page number must be greater than 0") int pageNo,
            @RequestParam(required = false, defaultValue = "10") @Min(value = 5) @Max(value = 50) int pageSize) {

        log.trace("searchForRecipes sent with query: {}, pageNo: {}, pageSize: {}", query, pageNo, pageSize);

        return recipeService.searchForRecipes(query, pageNo, pageSize);
    }

    @GetMapping(value = "/{id}", produces = APPLICATION_JSON_VALUE)
    @Operation(summary = "Get specific recipe details")
    public RecipeDetails retrieveRecipeDetails(@PathVariable int id) {
        return recipeService.recipeDetails(id);
    }
}
