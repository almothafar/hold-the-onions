package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Without a reserve, or with one below zero, the api doesn't start, since Spring Boot binds application.yaml to this record at startup.
class QuotaPropertiesUnitTest {

    @Test
    void theQuotaNeedsAReserve() {
        assertThatThrownBy(() -> new QuotaProperties(null)).isInstanceOf(IllegalArgumentException.class).hasMessage("api.quota.reserve is missing");
    }

    @Test
    void theReserveIsNotBelowZero() {
        assertThatThrownBy(() -> new QuotaProperties(new BigDecimal("-0.5")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.quota.reserve must be at least 0, but is -0.5");
    }

    // A reserve of 0 keeps nothing back for searches.
    @Test
    void theReserveMayBeZero() {
        assertThat(new QuotaProperties(BigDecimal.ZERO).reserve()).isZero();
    }
}
