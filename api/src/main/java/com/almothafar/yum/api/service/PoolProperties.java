package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Whether the api keeps the jokes and trivia it fetched from Spoonacular, to answer one of them when it has no new text; see {@link TextPool}.
 *
 * @param enabled switched on, the api keeps each joke and piece of trivia for at most an hour; switched off, the default, it keeps nothing. Stays off
 *                until Spoonacular gives written permission to cache.
 */
@ConfigurationProperties("api.pool")
public record PoolProperties(boolean enabled) {
}
