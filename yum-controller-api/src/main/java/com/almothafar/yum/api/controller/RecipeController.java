package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.dto.PaginatedResponse;
import com.almothafar.yum.api.dto.Recipe;
import com.almothafar.yum.api.dto.RecipeDetails;
import com.almothafar.yum.api.service.RecipeService;

import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static java.util.Objects.nonNull;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/recipes")
@Slf4j
public class RecipeController {

    private final RecipeService recipeService;

    @Autowired
    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @GetMapping()
    @Operation(summary = "Search for recipes by a name, getting back some recipes that contains that ingredient or name on it")
    public PaginatedResponse<Recipe> searchForRecipes(
            @RequestParam String query,
            @RequestParam(required = false, defaultValue = "0") int pageNo,
            @RequestParam(required = false, defaultValue = "10") int pageSize) {

        log.trace("searchForRecipes sent with query: {}, pageNo: {}, pageSize: {}", query, pageNo, pageSize);
        validateCommonParams(pageNo, pageSize);

        return recipeService.searchForRecipes(query, pageNo, pageSize);
    }

    @GetMapping(value = "/{id}", produces = APPLICATION_JSON_VALUE)
    @Operation(summary = "Get specific recipe details")
    public RecipeDetails retrieveRecipeDetails(@PathVariable int id) {
        return recipeService.recipeDetails(id);
    }

    private void validateCommonParams(int pageNo, int pageSize) {
        String errorMessage = null;

        if (pageNo < 0) {
            errorMessage = "Page number must be greater than or equal zero";
        } else if (pageSize < 1 || pageSize > 50) {
            errorMessage = "Invalid page size, should be between 1 and 50";
        }

        if (nonNull(errorMessage)) {
            log.error("Validation error: {}", errorMessage);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
        }

        log.trace("validateCommonParams passed and valued with values of pageNo: {}, pageSize: {}", pageNo, pageSize);
    }
}
