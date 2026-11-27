package com.almothafar.yum.api.service;

import java.time.Duration;

import static java.util.Objects.isNull;

/**
 * How often the api may ask Spoonacular for one kind of text, across all callers: at most {@code fetches} calls in any {@code period}. Each call costs a point
 * of Spoonacular's daily quota.
 *
 * @param fetches the most calls in any one period, at least 1
 * @param period  how long a call counts against the limit, longer than zero
 */
public record FetchLimit(int fetches, Duration period) {

    public FetchLimit {
        if (fetches < 1) {
            throw new IllegalArgumentException("fetches must be at least 1, but is " + fetches);
        }
        if (isNull(period) || !period.isPositive()) {
            throw new IllegalArgumentException("period must be longer than zero, but is " + period);
        }
    }
}
