package com.almothafar.yum.api.client;

import com.almothafar.yum.api.dto.PaginatedResultDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.SearchParams;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriBuilderFactory;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static java.util.Comparator.comparing;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static java.util.stream.Collectors.joining;

/**
 * The api's calls to Spoonacular, and the only class that knows its paths, its offsets and the parameter names it doesn't share with us. It answers in
 * our terms, turns Spoonacular's failures into statuses of ours, and keeps what Spoonacular's latest answer said is left of the day's quota. A recipe
 * search or recipe details asked for again while the {@link RecipeCache} keeps Spoonacular's answer come from it.
 */
@Slf4j
@Component
public class SpoonacularClient {
    private static final String BASE_URL = "https://api.spoonacular.com";
    // Builds every URL the client sends, so the recipe cache keeps an answer under the URL the request went to.
    private static final UriBuilderFactory URL_BUILDER_FACTORY = new DefaultUriBuilderFactory(BASE_URL);
    private static final String KEY_HEADER = "x-api-key";
    // What a call cost in points of the quota. Every answer Spoonacular charged for has it, and its error answers, which cost nothing, don't.
    private static final String QUOTA_REQUEST_HEADER = "X-API-Quota-Request";
    // The points of the day's quota left after a call, in the same answers. The quota resets at midnight UTC.
    private static final String QUOTA_LEFT_HEADER = "X-API-Quota-Left";
    // Points as Spoonacular writes them, such as 133.68; below zero too, in case a call costs more than was left.
    private static final Pattern POINTS_FORMAT = Pattern.compile("-?\\d+(\\.\\d+)?");
    // A run of spaces, tabs or line breaks in the user's text.
    private static final Pattern SPACING = Pattern.compile("\\s+");

    private static final String SEARCH_RECIPES_PATH = "/recipes/complexSearch";
    private static final String RECIPE_INFORMATION_PATH = "/recipes/{id}/information";
    private static final String RANDOM_JOKE_PATH = "/food/jokes/random";
    private static final String RANDOM_TRIVIA_PATH = "/food/trivia/random";

    private static final String OFFSET_PARAM = "offset";
    private static final String NUMBER_PARAM = "number";
    private static final String ADD_RECIPE_NUTRITION_PARAM = "addRecipeNutrition";
    private static final String INCLUDE_NUTRITION_PARAM = "includeNutrition";
    private static final String ADD_WINE_PAIRING_PARAM = "addWinePairing";
    // The search options Spoonacular names differently, as <ours, Spoonacular's>. The others go out under our names.
    private static final Map<String, String> SEARCH_OPTION_NAMES = Map.of("sortBy", "sort", "sortOrder", "sortDirection", "mealType", "type");
    // What the client reads Spoonacular's answers to a recipe search and to recipe details into.
    private static final TypeReference<PaginatedResultDTO<RecipeDetailsDTO>> SEARCH_ANSWER = new TypeReference<>() {
    };
    private static final TypeReference<RecipeDetailsDTO> RECIPE_ANSWER = new TypeReference<>() {
    };

    // The most results Spoonacular's search skips: it answers a larger offset as if it were this one.
    private static final int MAX_OFFSET = 900;
    // Enough of an error answer to log Spoonacular's message, which doesn't repeat the key.
    private static final int LOGGED_ERROR_BYTES = 500;

    private final RestClient restClient;
    // Spring Boot's, so the search options become Spoonacular's query with the api's Jackson settings.
    private final JsonMapper mapper;
    // The time that says which of Spoonacular's days it is.
    private final InstantSource time;
    private final RecipeCache recipeCache;
    // What the latest charged answer said is left of the quota, and on which day; null before the first one.
    private volatile QuotaLeft quotaLeft;

    public SpoonacularClient(
            RestClient.Builder restClientBuilder,
            @Value("${SPOONACULAR_API_KEY:}") String apiKey,
            JsonMapper mapper,
            InstantSource time,
            RecipeCache recipeCache
    ) {
        // Every call to Spoonacular needs the key, so the api doesn't start without one.
        if (isNull(apiKey) || apiKey.isBlank()) {
            throw new MissingSpoonacularKeyException();
        }

        this.restClient = restClientBuilder.uriBuilderFactory(URL_BUILDER_FACTORY)
                .defaultHeaders(headers -> {
                    headers.set(KEY_HEADER, apiKey);
                    headers.set(HttpHeaders.ACCEPT_CHARSET, "UTF-8");
                })
                .requestInterceptor(SpoonacularClient::failWhenUnreachable)
                .requestInterceptor(this::readQuotaLeft)
                .defaultStatusHandler(HttpStatusCode::isError, SpoonacularClient::failWithOurStatus)
                .build();
        this.mapper = mapper;
        this.time = time;
        this.recipeCache = recipeCache;
    }

    /**
     * What is left of today's quota, as Spoonacular's latest charged answer to any call said. Spoonacular's day ends at midnight UTC, when the quota
     * resets.
     *
     * @return the points left, or nothing before Spoonacular's first charged answer of the day
     */
    public Optional<BigDecimal> quotaLeftToday() {
        final QuotaLeft latest = quotaLeft;
        if (isNull(latest) || !latest.day().equals(today())) {
            return Optional.empty();
        }

        return Optional.of(latest.points());
    }

    /**
     * The last page of a recipe search Spoonacular can answer at this page size: it skips at most 900 results.
     *
     * @param pageSize the number of recipes a page holds
     * @return the number of that page, from 1
     */
    public int lastReachablePageNo(int pageSize) {
        return MAX_OFFSET / pageSize + 1;
    }

    /**
     * One page of the recipes that match the query and the search options, each with its nutrition.
     *
     * @param params   the query and the search options, under our names
     * @param pageNo   the page number, from 1 up to {@link #lastReachablePageNo(int)}
     * @param pageSize the number of recipes a page holds
     * @return the page, numbered as ours
     */
    public RecipePage searchRecipes(SearchParams params, int pageNo, int pageSize) {
        // Spoonacular has no pages: it takes the number of results to skip.
        final int offset = (pageNo - 1) * pageSize;
        final URI url = buildSearchQuery(URL_BUILDER_FACTORY.builder().path(SEARCH_RECIPES_PATH), params, offset, pageSize);

        final PaginatedResultDTO<RecipeDetailsDTO> response = recipeCache.answer(url, () -> {
            log.info("Retrieving recipes from {}?{}", SEARCH_RECIPES_PATH, params);
            return restClient.get().uri(url).retrieve().body(byte[].class);
        }, answer -> read(answer, SEARCH_ANSWER, "Failed to retrieve recipes"));

        // The page number back from the offset Spoonacular answered with.
        return new RecipePage(response.getResult(), response.getOffset() / pageSize + 1, response.getPageSize(), response.getTotal());
    }

    /**
     * A recipe with its nutrition, without wine pairing.
     *
     * @param id the recipe's Spoonacular id
     * @return the recipe; an id Spoonacular doesn't know is a 404 of ours
     */
    public RecipeDetailsDTO recipeDetails(int id) {
        final URI url = URL_BUILDER_FACTORY.builder()
                .path(RECIPE_INFORMATION_PATH)
                .queryParam(INCLUDE_NUTRITION_PARAM, true)
                .queryParam(ADD_WINE_PAIRING_PARAM, false)
                .build(id);

        return recipeCache.answer(url, () -> {
            log.info("Retrieving recipe information for ID {} from {}", id, RECIPE_INFORMATION_PATH);
            return restClient.get()
                    .uri(url)
                    .retrieve()
                    // An id Spoonacular doesn't know is the client's mistake; Spoonacular's other errors are handled for every call.
                    .onStatus(HttpStatus.NOT_FOUND::isSameCodeAs, (request, notFound) -> {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "There is no recipe with the id %d".formatted(id));
                    })
                    .body(byte[].class);
        }, answer -> read(answer, RECIPE_ANSWER, "Failed to retrieve recipe details"));
    }

    /**
     * @return a random food joke, or nothing when Spoonacular's answer has no text
     */
    public Optional<String> randomJoke() {
        return randomText(RANDOM_JOKE_PATH);
    }

    /**
     * @return a random food fact, or nothing when Spoonacular's answer has no text
     */
    public Optional<String> randomTrivia() {
        return randomText(RANDOM_TRIVIA_PATH);
    }

    // Spoonacular's random joke and random trivia both answer {"text": ...}.
    private Optional<String> randomText(String path) {
        log.info("Retrieving {}", path);

        final ObjectNode response = restClient.get().uri(path).retrieve().body(ObjectNode.class);

        if (isNull(response)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Spoonacular answered " + path + " without a body");
        }

        return response.path("text").asStringOpt();
    }

    // An answer's bytes, read into new objects every time; an answer without a body is a failure of ours.
    private <T> T read(byte[] answer, TypeReference<T> type, String reason) {
        if (isNull(answer)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, reason);
        }

        return mapper.readValue(answer, type);
    }

    private URI buildSearchQuery(UriBuilder uriBuilder, SearchParams params, int offset, int pageSize) {
        final UriBuilder base = uriBuilder.queryParam(OFFSET_PARAM, offset).queryParam(NUMBER_PARAM, pageSize).queryParam(ADD_RECIPE_NUTRITION_PARAM, true);

        // The query comes from here too, with the search options.
        final Map<String, Object> paramsMap = mapper.convertValue(params, new TypeReference<>() {
        });
        // The user's text goes in as URI variables, never into the URI template, where a brace would read as a variable of its own.
        final Map<String, Object> variables = new HashMap<>();

        paramsMap.forEach((key, value) -> {
            final String name = SEARCH_OPTION_NAMES.getOrDefault(key, key);
            // Spoonacular takes a list as one comma-separated value; passed as one object, it would go out as its toString(), "[a, b]".
            if (value instanceof Collection<?> values) {
                // An empty list filters nothing, so it is left out.
                if (!values.isEmpty()) {
                    // In one order whatever order they came in, which Spoonacular answers alike. A variable per item, joined by the template's commas, so
                    // the commas go out as they are and only the items are encoded.
                    final List<Object> items = values.stream().map(SpoonacularClient::normalised).distinct().sorted(comparing(String::valueOf)).toList();
                    final String placeholders = IntStream.range(0, items.size())
                            .mapToObj(index -> variable(variables, name + index, items.get(index)))
                            .collect(joining(","));
                    base.queryParam(name, placeholders);
                }
            } else if (nonNull(value)) {
                base.queryParam(name, variable(variables, name, normalised(value)));
            }
        });

        return base.build(variables);
    }

    // The user's text in lower case, with single spaces and none at either end, which Spoonacular answers as it answers the text as typed. Sent the same
    // way, "Chicken  Curry" and "chicken curry" are one request, and the recipe cache answers both. A number goes out as it is.
    private static Object normalised(Object value) {
        return value instanceof String text ? SPACING.matcher(text.strip()).replaceAll(" ").toLowerCase(Locale.ROOT) : value;
    }

    // Keeps one of the user's values as a URI variable and answers its placeholder.
    private static String variable(Map<String, Object> variables, String name, Object value) {
        variables.put(name, value);
        return "{" + name + "}";
    }

    // Spoonacular's error, as a status of ours: its 401 means the api's key is wrong, which is not the client's mistake.
    private static void failWithOurStatus(HttpRequest request, ClientHttpResponse response) throws IOException {
        final int status = response.getStatusCode().value();
        final String answer = new String(response.getBody().readNBytes(LOGGED_ERROR_BYTES), StandardCharsets.UTF_8);
        log.warn("Spoonacular answered {} to {}: {}", status, request.getURI().getPath(), answer);
        final boolean charged = response.getHeaders().containsHeader(QUOTA_REQUEST_HEADER);

        throw switch (status) {
            case 401 -> failure(charged, HttpStatus.BAD_GATEWAY, "Spoonacular rejected the api's key");
            case 402 -> failure(charged, HttpStatus.SERVICE_UNAVAILABLE, "Spoonacular's daily quota is used up; it resets at midnight UTC");
            case 429 -> failure(charged, HttpStatus.TOO_MANY_REQUESTS, "Spoonacular is getting more requests than it allows; try again in a minute");
            default -> failure(charged, HttpStatus.BAD_GATEWAY, "Spoonacular answered " + status);
        };
    }

    // A failure Spoonacular charged nothing for says so, so that it doesn't count against a fetch limit.
    private static ResponseStatusException failure(boolean charged, HttpStatus status, String reason) {
        return charged ? new ResponseStatusException(status, reason) : new UnchargedSpoonacularFailureException(status, reason);
    }

    // A call that gets no answer, because Spoonacular is slow or out of reach. The JDK client reports a timeout as HttpTimeoutException, other clients
    // as SocketTimeoutException.
    private static ClientHttpResponse failWhenUnreachable(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        try {
            return execution.execute(request, body);
        } catch (HttpTimeoutException | SocketTimeoutException ex) {
            log.warn("Spoonacular didn't answer {} in time: {}", request.getURI().getPath(), ex.toString());
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Spoonacular didn't answer in time", ex);
        } catch (IOException ex) {
            log.warn("Couldn't reach Spoonacular for {}: {}", request.getURI().getPath(), ex.toString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Couldn't reach Spoonacular", ex);
        }
    }

    // Keeps what an answer says is left of the quota, under the day the call went out on: an answer that comes back after midnight UTC may speak for
    // the day that ended, so the new day starts unknown. An error answer that cost nothing says nothing, and the latest value stays.
    private ClientHttpResponse readQuotaLeft(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        final LocalDate day = today();
        final ClientHttpResponse response = execution.execute(request, body);
        final String points = response.getHeaders().getFirst(QUOTA_LEFT_HEADER);

        if (nonNull(points)) {
            if (POINTS_FORMAT.matcher(points).matches()) {
                quotaLeft = new QuotaLeft(new BigDecimal(points), day);
            } else {
                log.warn("Spoonacular answered {} with {} \"{}\", which isn't a number of points", request.getURI().getPath(), QUOTA_LEFT_HEADER, points);
            }
        }

        return response;
    }

    // Spoonacular's day, which starts at midnight UTC.
    private LocalDate today() {
        return LocalDate.ofInstant(time.instant(), ZoneOffset.UTC);
    }

    // The points of the quota left on one of Spoonacular's days.
    private record QuotaLeft(BigDecimal points, LocalDate day) {
    }

    /**
     * A page of a recipe search, numbered as ours.
     *
     * @param recipes  the recipes on the page
     * @param pageNo   the page number, from 1
     * @param pageSize the number of recipes a page holds
     * @param total    the number of recipes the search found, on every page
     */
    public record RecipePage(List<RecipeDetailsDTO> recipes, int pageNo, int pageSize, int total) {
    }
}
