package com.almothafar.yum.api.common;

import com.almothafar.yum.api.client.RecipeCache;
import com.almothafar.yum.api.client.RecipeCacheProperties;

import org.springframework.util.unit.DataSize;

import java.time.Duration;

// A recipe cache for unit tests that create the client themselves: switched on as application.yaml has it, or switched off, so that every call reaches
// the stand-in Spoonacular.
public final class TestRecipeCache {

    // The settings application.yaml ships, which YumControllerApiApplicationTests checks.
    public static final RecipeCacheProperties SHIPPED = new RecipeCacheProperties(true, Duration.ofMinutes(59), DataSize.ofMegabytes(32));

    private TestRecipeCache() {
    }

    public static RecipeCache on() {
        return new RecipeCache(SHIPPED);
    }

    public static RecipeCache off() {
        return new RecipeCache(new RecipeCacheProperties(false, SHIPPED.keepFor(), SHIPPED.maxSize()));
    }
}
