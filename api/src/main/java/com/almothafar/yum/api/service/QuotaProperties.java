package com.almothafar.yum.api.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

import static java.util.Objects.isNull;

/**
 * How much of Spoonacular's daily quota the api keeps for searches; see {@link QuotaReserve}.
 *
 * @param reserve the points of the day's quota below which the api stops asking for jokes and trivia, at least 0. With 0 it stops only once an
 *                answer shows the quota overspent.
 */
@ConfigurationProperties("api.quota")
public record QuotaProperties(BigDecimal reserve) {

    public QuotaProperties {
        if (isNull(reserve)) {
            throw new IllegalArgumentException("api.quota.reserve is missing");
        }
        if (reserve.signum() < 0) {
            throw new IllegalArgumentException("api.quota.reserve must be at least 0, but is " + reserve);
        }
    }
}
