package com.almothafar.yum.api;

import com.almothafar.yum.api.client.RecipeCacheProperties;
import com.almothafar.yum.api.common.TestRecipeCache;
import com.almothafar.yum.api.controller.MiscController;
import com.almothafar.yum.api.controller.RecipeController;
import com.almothafar.yum.api.service.FetchLimit;
import com.almothafar.yum.api.service.JokeProperties;
import com.almothafar.yum.api.service.QuotaProperties;
import com.almothafar.yum.api.service.TriviaProperties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;

import static com.almothafar.yum.api.client.SpoonacularTerms.KEEP_AT_MOST;
import static java.util.Objects.isNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@SpringBootTest(properties = "SPOONACULAR_API_KEY=MOCK-API-KEY")
@ExtendWith(OutputCaptureExtension.class)
class YumControllerApiApplicationTests {

    private final MiscController miscController;
    private final RecipeController recipeController;
    private final HttpClientSettings httpClientSettings;
    private final JokeProperties jokeProperties;
    private final TriviaProperties triviaProperties;
    private final QuotaProperties quotaProperties;
    private final RecipeCacheProperties recipeCacheProperties;

    @Autowired
    YumControllerApiApplicationTests(
            MiscController miscController,
            RecipeController recipeController,
            HttpClientSettings httpClientSettings,
            JokeProperties jokeProperties,
            TriviaProperties triviaProperties,
            QuotaProperties quotaProperties,
            RecipeCacheProperties recipeCacheProperties
    ) {
        this.miscController = miscController;
        this.recipeController = recipeController;
        this.httpClientSettings = httpClientSettings;
        this.jokeProperties = jokeProperties;
        this.triviaProperties = triviaProperties;
        this.quotaProperties = quotaProperties;
        this.recipeCacheProperties = recipeCacheProperties;
    }

    @Test
    void contextLoads() {
        assertThat(miscController).isNotNull();
        assertThat(recipeController).isNotNull();
    }

    // The settings of every RestClient the api builds, so of its calls to Spoonacular.
    @Test
    void callsToSpoonacularGiveUpWhenItDoesNotAnswer() {
        assertThat(httpClientSettings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
        assertThat(httpClientSettings.readTimeout()).isEqualTo(Duration.ofSeconds(7));
    }

    // One phrase of each group in application.yaml, and one of several words.
    @Test
    void jokesAboutReligionAreRecognisedByThePhrasesInTheConfiguration() {
        assertThat(jokeProperties.blockedPhrases()).contains("Allah", "Satan", "Muslim", "Quran", "Christmas", "Judgment Day");
    }

    // At most 20 points of the key's daily quota go to the login page's texts.
    @Test
    void theApiAsksSpoonacularForTenJokesAndTenTriviaADayAtMost() {
        assertThat(jokeProperties.fetchLimit()).isEqualTo(new FetchLimit(10, Duration.ofDays(1)));
        assertThat(triviaProperties.fetchLimit()).isEqualTo(new FetchLimit(10, Duration.ofDays(1)));
    }

    // About 11 searches of 12 recipes, at 1.72 points each.
    @Test
    void theApiKeepsTwentyPointsOfTheDaysQuotaForSearches() {
        assertThat(quotaProperties.reserve()).isEqualByComparingTo("20");
    }

    // As long as the api keeps anything from Spoonacular, and as the unit tests that switch the recipe cache on have it.
    @Test
    void theApiKeepsRecipeSearchesAndRecipeDetailsAsLongAsSpoonacularAllowsLessAMinute() {
        assertThat(recipeCacheProperties.keepFor()).isEqualTo(KEEP_AT_MOST);
        assertThat(recipeCacheProperties).isEqualTo(TestRecipeCache.SHIPPED);
    }

    // Skipped on a machine with the key in its environment, which CI never has.
    @Test
    void theApiDoesNotStartWithoutAKeyAndSaysWhy(CapturedOutput output) {
        assumeTrue(isNull(System.getenv("SPOONACULAR_API_KEY")), "SPOONACULAR_API_KEY is set in this environment");

        assertThatException().isThrownBy(() -> new SpringApplicationBuilder(YumControllerApiApplication.class).web(WebApplicationType.NONE).run().close());
        assertThat(output).containsIgnoringNewLines("""
                APPLICATION FAILED TO START
                ***************************

                Description:

                SPOONACULAR_API_KEY is not set: the api needs a Spoonacular key.

                Action:

                Set SPOONACULAR_API_KEY to the key in your Spoonacular console: https://spoonacular.com/food-api/console#Profile
                """);
    }
}
