package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.client.UnchargedSpoonacularFailureException;
import com.almothafar.yum.api.common.SpringJsonMapper;
import com.almothafar.yum.api.common.TestRecipeCache;
import com.almothafar.yum.api.model.SearchParams;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.almothafar.yum.api.common.RecipeTestData.spoonacularPage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Spoonacular is replaced on the client's RestClient, as in RecipeServiceImpUnitTest. SpoonacularClientUnitTest checks the URLs and Spoonacular's failures.
class MiscServiceImpUnitTest {

    private static final String JOKES_URL = "https://api.spoonacular.com/food/jokes/random";
    private static final String TRIVIA_URL = "https://api.spoonacular.com/food/trivia/random";
    private static final String SEARCH_URL = "https://api.spoonacular.com/recipes/complexSearch?";
    private static final String QUOTA_LEFT_HEADER = "X-API-Quota-Left";
    private static final String CLEAN_JOKE = "Any salad can be a Caesar salad if you stab it enough.";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<String> BLOCKED_PHRASES = List.of("God", "priest", "Judgment Day");
    private static final FetchLimit TEN_A_DAY = new FetchLimit(10, Duration.ofDays(1));
    private static final FetchLimit ONE_A_DAY = new FetchLimit(1, Duration.ofDays(1));
    private static final PoolProperties POOL_ON = new PoolProperties(true);
    private static final PoolProperties POOL_OFF = new PoolProperties(false);
    // As application.yaml has it, which YumControllerApiApplicationTests checks.
    private static final QuotaProperties RESERVE_OF_20 = new QuotaProperties(new BigDecimal("20"));
    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");

    // The time the limits count in: it stands still unless a test moves it.
    private Instant now = START;

    private MockRestServiceServer spoonacular;

    private SpoonacularClient client;

    private MiscServiceImp miscService;

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        client = new SpoonacularClient(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get(), () -> now, TestRecipeCache.off());
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY);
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

    // Past the limit the api doesn't ask Spoonacular, so a third request would fail the test.
    @Test
    void tellMeRandomJokeAnswersTheFallbackJokeWithoutAskingPastTheLimit() {
        miscService = withLimits(new FetchLimit(2, Duration.ofDays(1)), TEN_A_DAY);
        expectJoke(CLEAN_JOKE);
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    // A skipped joke's try costs a point too, so it counts: the limit allows no third try.
    @Test
    void tellMeRandomJokeCountsEveryTryAgainstTheLimit() {
        miscService = withLimits(new FetchLimit(2, Duration.ofDays(1)), TEN_A_DAY);
        expectJoke("Thank God it's Friday, said the fish.");
        expectJoke("A priest walks into a bakery.");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    // A minute short of the period the first try still counts; once it has passed, the api asks Spoonacular again.
    @Test
    void tellMeRandomJokeAsksSpoonacularAgainOnceThePeriodHasPassed() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY);
        expectJoke(CLEAN_JOKE);
        expectJoke("Why did the cookie go to the doctor? It felt crummy.");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        now = START.plus(Duration.ofDays(1)).minus(Duration.ofMinutes(1));
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
        now = START.plus(Duration.ofDays(1));
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("Why did the cookie go to the doctor? It felt crummy.");
    }

    // Spoonacular charged nothing for the failed try, so the next request may still ask.
    @Test
    void tellMeRandomJokeDoesNotCountATrySpoonacularChargesNothingFor() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY);
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(withServerError());
        expectJoke(CLEAN_JOKE);

        assertThatThrownBy(() -> miscService.tellMeRandomJoke()).isInstanceOf(UnchargedSpoonacularFailureException.class);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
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

    @Test
    void tellMeRandomTriviaAnswersTheFallbackWithoutAskingPastTheLimit() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY);
        expectTrivia("Honey never spoils.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    // A minute short of the period the first call still counts; once it has passed, the api asks Spoonacular again.
    @Test
    void tellMeRandomTriviaAsksSpoonacularAgainOnceThePeriodHasPassed() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY);
        expectTrivia("Honey never spoils.");
        expectTrivia("Carrots were once purple.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        now = START.plus(Duration.ofDays(1)).minus(Duration.ofMinutes(1));
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
        now = START.plus(Duration.ofDays(1));
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Carrots were once purple.");
    }

    // Spoonacular charged nothing for the failed call, so the next request may still ask.
    @Test
    void tellMeRandomTriviaDoesNotCountACallSpoonacularChargesNothingFor() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY);
        spoonacular.expect(requestTo(TRIVIA_URL)).andRespond(withServerError());
        expectTrivia("Honey never spoils.");

        assertThatThrownBy(() -> miscService.tellMeRandomTrivia()).isInstanceOf(UnchargedSpoonacularFailureException.class);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    // Trivia states facts, so the phrases that skip a joke don't skip it.
    @Test
    void tellMeRandomTriviaPassesOnTriviaWithABlockedPhrase() {
        expectTrivia("Monks and priests brewed much of medieval Europe's beer.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Monks and priests brewed much of medieval Europe's beer.");
    }

    // Past the limit, a request that would get the fallback joke gets the joke Spoonacular gave earlier, without a request.
    @Test
    void tellMeRandomJokeAnswersAJokeFromThePoolPastTheLimit() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    // Spoonacular's terms allow an hour at most: a second short of it the joke is still answered, at the hour it is gone.
    @Test
    void tellMeRandomJokeNeverAnswersAJokeFromThePoolOnceItsHourHasPassed() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        now = START.plus(Duration.ofHours(1)).minusSeconds(1);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        now = START.plus(Duration.ofHours(1));
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    // The limit refuses the second try, and the joke about religion isn't in the pool to answer instead.
    @Test
    void tellMeRandomJokeDoesNotPoolAJokeAboutReligion() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke("Thank God it's Friday, said the fish.");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    @Test
    void tellMeRandomJokeAnswersAJokeFromThePoolWhenEveryTryIsAboutReligion() {
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke(CLEAN_JOKE);
        expectJoke("Thank God it's Friday, said the fish.");
        expectJoke("A priest walks into a bakery.");
        expectJoke("On Judgment Day, every soup is judged.");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    @Test
    void tellMeRandomJokeAnswersAJokeFromThePoolWhenTheAnswerHasNoJokeText() {
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke(CLEAN_JOKE);
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(withSuccess("{}", APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    @Test
    void tellMeRandomJokeKeepsNothingWithThePoolSwitchedOff() {
        miscService = withLimits(ONE_A_DAY, TEN_A_DAY, POOL_OFF);
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    @Test
    void tellMeRandomTriviaAnswersTriviaFromThePoolPastTheLimit() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY, POOL_ON);
        expectTrivia("Honey never spoils.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    @Test
    void tellMeRandomTriviaNeverAnswersTriviaFromThePoolOnceItsHourHasPassed() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY, POOL_ON);
        expectTrivia("Honey never spoils.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        now = START.plus(Duration.ofHours(1)).minusSeconds(1);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        now = START.plus(Duration.ofHours(1));
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    @Test
    void tellMeRandomTriviaAnswersTriviaFromThePoolWhenTheAnswerHasNoTriviaText() {
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY, POOL_ON);
        expectTrivia("Honey never spoils.");
        spoonacular.expect(requestTo(TRIVIA_URL)).andRespond(withSuccess("{}", APPLICATION_JSON));

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    // Each kind has a pool of its own: trivia without text doesn't answer the joke in the jokes' pool.
    @Test
    void tellMeRandomTriviaNeverAnswersAJokeFromThePool() {
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY, POOL_ON);
        expectJoke(CLEAN_JOKE);
        spoonacular.expect(requestTo(TRIVIA_URL)).andRespond(withSuccess("{}", APPLICATION_JSON));

        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    @Test
    void tellMeRandomTriviaKeepsNothingWithThePoolSwitchedOff() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY, POOL_OFF);
        expectTrivia("Honey never spoils.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    // Below the reserve, the next joke and trivia aren't asked for: a request would fail the test.
    @Test
    void anAnswerBelowTheReserveStopsTheNextJokeAndTrivia() {
        expectTriviaWithQuotaLeft("Honey never spoils.", "19.99");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
    }

    // Each try at a joke costs a point, so the reserve is checked before each: a joke about religion whose answer is below it gets no second try.
    @Test
    void anAnswerBelowTheReserveStopsTheNextTryAtAJoke() {
        expectJokeWithQuotaLeft("Thank God it's Friday, said the fish.", "19.99");

        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
    }

    @Test
    void anAnswerWithTheReserveLeftDoesNotStopTheNextJokeAndTrivia() {
        expectTriviaWithQuotaLeft("Honey never spoils.", "20");
        expectJoke(CLEAN_JOKE);
        expectTrivia("Carrots were once purple.");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Carrots were once purple.");
    }

    // Searches spend the quota, and the reserve never stops one: the second search goes out below it, and its answer starts the jokes again.
    @Test
    void aLaterAnswerWithTheReserveLeftStartsTheJokesAgain() {
        expectSearchWithQuotaLeft("12.5");
        expectSearchWithQuotaLeft("40");
        expectJoke(CLEAN_JOKE);

        client.searchRecipes(new SearchParams("pasta"), 1, 12);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
        client.searchRecipes(new SearchParams("salad"), 1, 12);
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    // The quota resets at midnight UTC, and the api asks again without waiting for an answer to say so.
    @Test
    void theJokesStartAgainAtMidnightUtc() {
        expectTriviaWithQuotaLeft("Honey never spoils.", "3.5");
        expectJoke(CLEAN_JOKE);

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        now = Instant.parse("2026-11-27T23:59:59Z");
        assertThat(miscService.tellMeRandomJoke()).isEqualTo("No joke for today :(");
        now = Instant.parse("2026-11-28T00:00:00Z");
        assertThat(miscService.tellMeRandomJoke()).isEqualTo(CLEAN_JOKE);
    }

    // With one trivia call a day, the call the reserve stopped would have been the one: it wasn't made, so the limit still allows it.
    @Test
    void aCallTheReserveStopsDoesNotCountAgainstTheLimit() {
        miscService = withLimits(TEN_A_DAY, ONE_A_DAY);
        expectSearchWithQuotaLeft("12.5");
        expectSearchWithQuotaLeft("40");
        expectTrivia("Honey never spoils.");

        client.searchRecipes(new SearchParams("pasta"), 1, 12);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("No trivia for today :(");
        client.searchRecipes(new SearchParams("salad"), 1, 12);
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    @Test
    void belowTheReserveTheTriviaComesFromThePool() {
        miscService = withLimits(TEN_A_DAY, TEN_A_DAY, POOL_ON);
        expectTriviaWithQuotaLeft("Honey never spoils.", "19.99");

        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
        assertThat(miscService.tellMeRandomTrivia()).isEqualTo("Honey never spoils.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void theServiceIsNotCreatedWithABlankBlockedPhrase(String phrase) {
        final JokeProperties jokeProperties = new JokeProperties(List.of("God", phrase), TEN_A_DAY);

        assertThatThrownBy(() -> new MiscServiceImp(client, jokeProperties, new TriviaProperties(TEN_A_DAY), POOL_OFF, RESERVE_OF_20, () -> now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.jokes.blocked-phrases has a blank phrase, which would block every joke");
    }

    // The pool switched off, so a test sees only what Spoonacular or the fallback answers.
    private MiscServiceImp withLimits(FetchLimit jokes, FetchLimit trivia) {
        return withLimits(jokes, trivia, POOL_OFF);
    }

    private MiscServiceImp withLimits(FetchLimit jokes, FetchLimit trivia, PoolProperties pool) {
        return new MiscServiceImp(client, new JokeProperties(BLOCKED_PHRASES, jokes), new TriviaProperties(trivia), pool, RESERVE_OF_20, () -> now);
    }

    private void expectJoke(String text) {
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(textAnswer(text));
    }

    private void expectTrivia(String text) {
        spoonacular.expect(requestTo(TRIVIA_URL)).andRespond(textAnswer(text));
    }

    // A joke whose answer says how many points of the day's quota are left.
    private void expectJokeWithQuotaLeft(String text, String points) {
        spoonacular.expect(requestTo(JOKES_URL)).andRespond(textAnswer(text).header(QUOTA_LEFT_HEADER, points));
    }

    // Trivia whose answer says how many points of the day's quota are left.
    private void expectTriviaWithQuotaLeft(String text, String points) {
        spoonacular.expect(requestTo(TRIVIA_URL)).andRespond(textAnswer(text).header(QUOTA_LEFT_HEADER, points));
    }

    // A search that found nothing, whose answer says how many points of the day's quota are left.
    private void expectSearchWithQuotaLeft(String points) {
        spoonacular.expect(requestTo(startsWith(SEARCH_URL)))
                .andRespond(withSuccess(spoonacularPage(0, 12, 0), APPLICATION_JSON).header(QUOTA_LEFT_HEADER, points));
    }

    // A joke or trivia as Spoonacular answers it.
    private static DefaultResponseCreator textAnswer(String text) {
        return withSuccess(JSON.writeValueAsString(Map.of("text", text)), APPLICATION_JSON);
    }
}
