package com.almothafar.yum.api.client;

import java.time.Duration;

/**
 * How long the api may keep what Spoonacular answers, which the {@link RecipeCache} and the pool of jokes and trivia both follow.
 * <p>
 * Spoonacular's terms (https://spoonacular.com/food-api/terms, "Prohibitions", last updated April 16, 2026) forbid storing what its API provides, except
 * that "With prior written permission from spoonacular, you may cache user-requested data to improve performance" "(for a maximum of 1 hour). After 1
 * hour, you must delete your cache and refresh the data via the spoonacular API." The FAQ on its pricing page (https://spoonacular.com/food-api/pricing,
 * "Can I cache data?") gives the first sentence without the permission condition, and the api relies on the FAQ, as issue #148 records: the permission
 * was asked for and never answered. So what the api keeps stays in memory only, each can be switched off, and an answer is dropped once its time is up
 * even when nothing asks for anything.
 */
public final class SpoonacularTerms {

    /**
     * The longest the api keeps an answer from Spoonacular: a minute short of the hour Spoonacular allows, because what drops an answer whose time is up
     * can run a little after it. Don't make it longer.
     */
    public static final Duration KEEP_AT_MOST = Duration.ofMinutes(59);

    private SpoonacularTerms() {
    }
}
