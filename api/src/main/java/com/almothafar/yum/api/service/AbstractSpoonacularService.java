package com.almothafar.yum.api.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;

import static java.util.Objects.isNull;

@Slf4j
public abstract class AbstractSpoonacularService {
    protected static final String SPOONACULAR_BASE_URL = "https://api.spoonacular.com";
    protected static final String SPOONACULAR_AUTH_HEADER = "x-api-key";
    // Enough of an error answer to log Spoonacular's message, which doesn't repeat the key.
    private static final int LOGGED_ERROR_BYTES = 500;

    protected final RestClient restClient;

    public AbstractSpoonacularService(
            RestClient.Builder restClientBuilder,
            String apiKey
    ) {
        // Every call to Spoonacular needs the key, so the api doesn't start without one.
        if (isNull(apiKey) || apiKey.isBlank()) {
            throw new MissingSpoonacularKeyException();
        }

        this.restClient = restClientBuilder.baseUrl(SPOONACULAR_BASE_URL)
                .defaultHeaders(headers -> {
                    headers.set(SPOONACULAR_AUTH_HEADER, apiKey);
                    headers.set(HttpHeaders.ACCEPT_CHARSET, "UTF-8");
                })
                .requestInterceptor(AbstractSpoonacularService::failWhenUnreachable)
                .defaultStatusHandler(HttpStatusCode::isError, AbstractSpoonacularService::failWithOurStatus)
                .build();
    }

    // Spoonacular's error, as a status of ours: its 401 means the api's key is wrong, which is not the client's mistake.
    private static void failWithOurStatus(HttpRequest request, ClientHttpResponse response) throws IOException {
        final int status = response.getStatusCode().value();
        final String answer = new String(response.getBody().readNBytes(LOGGED_ERROR_BYTES), StandardCharsets.UTF_8);
        log.warn("Spoonacular answered {} to {}: {}", status, request.getURI().getPath(), answer);

        throw switch (status) {
            case 401 -> new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Spoonacular rejected the api's key");
            case 402 -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Spoonacular's daily quota is used up; it resets at midnight UTC");
            case 429 -> new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Spoonacular is getting more requests than it allows; try again in a minute");
            default -> new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Spoonacular answered " + status);
        };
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
}
