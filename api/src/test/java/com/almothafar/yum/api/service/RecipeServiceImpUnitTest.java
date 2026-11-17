package com.almothafar.yum.api.service;

import com.almothafar.yum.api.model.SearchParams;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeServiceImpUnitTest {

    @Mock
    private RestClient.Builder restClientBuilder;

    @Mock
    private RestClient restClient;

    private RecipeServiceImp recipeService;

    @BeforeEach
    void setup() {
        when(restClientBuilder.baseUrl(any(String.class))).thenReturn(restClientBuilder);
        when(restClientBuilder.defaultHeaders(any())).thenReturn(restClientBuilder);
        when(restClientBuilder.build()).thenReturn(restClient);
        recipeService = new RecipeServiceImp(restClientBuilder, "MOCK-API-KEY");
    }

    @Test
    void searchForRecipesTests() {
        assertThatThrownBy(() -> recipeService.searchForRecipes(null, 1, 10))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Missing search parameters")
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasMessageContaining("Missing search parameters");

        assertThatThrownBy(() -> recipeService.searchForRecipes(new SearchParams(null), 1, 10))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Missing required parameter: \"query\"")
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasMessageContaining("Missing required parameter: \"query\"");
    }
}