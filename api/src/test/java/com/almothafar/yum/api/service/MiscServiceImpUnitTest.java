package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.common.SpringJsonMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Spoonacular is replaced on the client's RestClient, as in RecipeServiceImpUnitTest. SpoonacularClientUnitTest checks the URLs and Spoonacular's failures.
class MiscServiceImpUnitTest {

    private static final String JOKES_URL = "https://api.spoonacular.com/food/jokes/random";
    private static final String CLEAN_JOKE = "Any salad can be a Caesar salad if you stab it enough.";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private MockRestServiceServer spoonacular;

    private MiscServiceImp miscService;

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        final SpoonacularClient client = new SpoonacularClient(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get());
        miscService = new MiscServiceImp(client, new JokeProperties(List.of("God", "priest", "Judgment Day")));
    }

    @AfterEach
    void verifySpoonacularRequests() {
        spoonacular.verify();
    }

    @Test
    void tellMeRandomJokeReturnsTheJokeText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andRespond(withSuccess("""
                        {"text": "Any salad can be a Caesar salad if you stab it enough."}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("Any salad can be a Caesar salad if you stab it enough.");
    }

    @Test
    void tellMeRandomJokeFallsBackWhenTheJokeTextIsNull() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andRespond(withSuccess("""
                        {"text": null}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    @Test
    void tellMeRandomJokeFallsBackWhenTheAnswerHasNoJokeText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andRespond(withSuccess("{}", APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    @Test
    void tellMeRandomJokeSkipsAJokeAboutReligionAndAsksForAnother() {
        expectJoke("Thank God it's Friday, said the fish.");
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    // Three tries, three points of quota, and no fourth request.
    @Test
    void tellMeRandomJokeAnswersTheFallbackJokeWhenEveryTryIsAboutReligion() {
        expectJoke("Thank God it's Friday, said the fish.");
        expectJoke("A priest walks into a bakery.");
        expectJoke("On Judgment Day, every soup is judged.");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    // Whole words in any case, also with a trailing s or 's, and the words of a phrase apart by any white space.
    @ParameterizedTest
    @ValueSource(strings = {"THANK GOD for soup", "thank god for soup", "Two priests walk into a bar", "The priest's soup", "God's own kitchen",
            "God\u2019s own kitchen", "The gods of pasta", "A God-given pie", "Judgment\n  day came for the soup"})
    void tellMeRandomJokeSkipsAJokeWithABlockedPhrase(String joke) {
        expectJoke(joke);
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"A goddess of the grill", "A demigod of the grill", "Godiva makes chocolate", "Godzilla eats sushi", "That was a judgment call"})
    void tellMeRandomJokePassesAJokeThatHasABlockedPhraseOnlyInsideOtherWords(String joke) {
        expectJoke(joke);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(joke);
    }

    @Test
    void tellMeRandomTriviaReturnsTheTriviaText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                .andRespond(withSuccess("""
                        {"text": "Honey never spoils."}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\": null}"})
    void tellMeRandomTriviaFallsBackWhenTheAnswerHasNoTriviaText(String answer) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(withSuccess(answer, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    // Trivia states facts, so the phrases that skip a joke don't skip it.
    @Test
    void tellMeRandomTriviaPassesOnTriviaWithABlockedPhrase() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                .andRespond(withSuccess("""
                        {"text": "Monks and priests brewed much of medieval Europe's beer."}
                        """, APPLICATION_JSON));

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Monks and priests brewed much of medieval Europe's beer.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void theServiceIsNotCreatedWithABlankBlockedPhrase(String phrase) {
        final SpoonacularClient client = new SpoonacularClient(RestClient.builder(), "MOCK-API-KEY", SpringJsonMapper.get());

        assertThatThrownBy(() -> new MiscServiceImp(client, new JokeProperties(List.of("God", phrase))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.jokes.blocked-phrases has a blank phrase, which would block every joke");
    }

    private void expectJoke(String text) {
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(withSuccess(JSON.writeValueAsString(Map.of("text", text)), APPLICATION_JSON));
    }
}
