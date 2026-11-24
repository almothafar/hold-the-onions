package com.almothafar.yum.api.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

// Spoonacular is replaced on the service's own RestClient, as in RecipeServiceImpUnitTest.
class MiscServiceImpUnitTest {

    private static final String JOKES_URL = "https://api.spoonacular.com/food/jokes/random";
    private static final String CLEAN_JOKE = "Any salad can be a Caesar salad if you stab it enough.";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private MockRestServiceServer spoonacular;

    private MiscServiceImp miscService;

    // What Spoonacular does, and the status and reason a client gets for it. The two timeouts are how the JDK client and the others report one.
    private static Stream<Arguments> spoonacularFailuresProvider() {
        return Stream.of(
                Arguments.of(named("401 Unauthorized", withUnauthorizedRequest()), HttpStatus.BAD_GATEWAY, "Spoonacular rejected the api's key"),
                Arguments.of(named("402 Payment Required", withStatus(HttpStatus.PAYMENT_REQUIRED)), HttpStatus.SERVICE_UNAVAILABLE,
                        "Spoonacular's daily quota is used up; it resets at midnight UTC"),
                Arguments.of(named("429 Too Many Requests", withTooManyRequests()), HttpStatus.TOO_MANY_REQUESTS,
                        "Spoonacular is getting more requests than it allows; try again in a minute"),
                Arguments.of(named("500 Internal Server Error", withServerError()), HttpStatus.BAD_GATEWAY, "Spoonacular answered 500"),
                Arguments.of(named("the JDK client's timeout", withException(new HttpTimeoutException("request timed out"))), HttpStatus.GATEWAY_TIMEOUT,
                        "Spoonacular didn't answer in time"),
                Arguments.of(named("a socket timeout", withException(new SocketTimeoutException("Read timed out"))), HttpStatus.GATEWAY_TIMEOUT,
                        "Spoonacular didn't answer in time"),
                Arguments.of(named("a refused connection", withException(new ConnectException("Connection refused"))), HttpStatus.BAD_GATEWAY,
                        "Couldn't reach Spoonacular")
        );
    }

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        miscService = new MiscServiceImp(restClientBuilder, "MOCK-API-KEY", new JokeProperties(List.of("God", "priest", "Judgment Day")));
    }

    @AfterEach
    void verifySpoonacularRequests() {
        spoonacular.verify();
    }

    @Test
    void tellMeRandomJokeSendsTheKeyAndReturnsTheJokeText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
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

    @ParameterizedTest
    @MethodSource("spoonacularFailuresProvider")
    void tellMeRandomJokeAnswersSpoonacularsFailureWithAStatusOfOurs(ResponseCreator failure, HttpStatus status, String reason) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random")).andRespond(failure);

        assertThatThrownBy(() -> miscService.tellMeRandomJoke())
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", reason)
                .hasFieldOrPropertyWithValue("status", status);
    }

    @Test
    void tellMeRandomTriviaSendsTheKeyAndReturnsTheTriviaText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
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
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void theServiceIsNotCreatedWithoutAKey(String apiKey) {
        assertThatThrownBy(() -> new MiscServiceImp(RestClient.builder(), apiKey, new JokeProperties(List.of())))
                .isInstanceOf(MissingSpoonacularKeyException.class)
                .hasMessage("SPOONACULAR_API_KEY is not set: the api needs a Spoonacular key");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void theServiceIsNotCreatedWithABlankBlockedPhrase(String phrase) {
        assertThatThrownBy(() -> new MiscServiceImp(RestClient.builder(), "MOCK-API-KEY", new JokeProperties(List.of("God", phrase))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.jokes.blocked-phrases has a blank phrase, which would block every joke");
    }

    private void expectJoke(String text) {
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(withSuccess(JSON.writeValueAsString(Map.of("text", text)), APPLICATION_JSON));
    }
}
