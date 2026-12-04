package com.almothafar.yum.api.common;

import com.almothafar.yum.api.client.RecipeCache;
import com.almothafar.yum.api.client.SpoonacularClient;

import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.InstantSource;

/**
 * The api's real client, with a stand-in Spoonacular bound to its own RestClient, for unit tests that check what the client sends or what the api makes
 * of Spoonacular's answers. Every test that creates the client goes through here, except the one that checks it needs a key.
 *
 * @param server the stand-in Spoonacular, which a test tells what to expect and what to answer
 * @param client the client, with the key MOCK-API-KEY
 */
public record TestSpoonacular(MockRestServiceServer server, SpoonacularClient client) {

    /**
     * @param time        the time that says which of Spoonacular's days it is
     * @param recipeCache the recipe cache, from {@link TestRecipeCache}
     * @return the client and the stand-in Spoonacular it calls
     */
    public static TestSpoonacular connect(InstantSource time, RecipeCache recipeCache) {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        final MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();

        return new TestSpoonacular(server, new SpoonacularClient(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get(), time, recipeCache));
    }
}
