package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Whether the api keeps the jokes and trivia it fetched from Spoonacular, to answer one of them when it has no new text; see {@link TextPool}.
 *
 * @param enabled switched on, as application.yaml has it, the api keeps each joke and piece of trivia for at most an hour; switched off, as it is when
 *                nothing sets it, it keeps nothing. {@link TextPool} says what keeping them rests on.
 */
@ConfigurationProperties("api.pool")
public record PoolProperties(boolean enabled) {
}
