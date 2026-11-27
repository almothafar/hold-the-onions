package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// The reserve against what a test says Spoonacular's latest answer left of today's quota.
@ExtendWith(OutputCaptureExtension.class)
class QuotaReserveUnitTest {

    // Nothing before the day's first charged answer.
    private Optional<BigDecimal> left = Optional.empty();

    private final QuotaReserve reserveOf20 = new QuotaReserve(new BigDecimal("20"), () -> left);

    // It can't tell what is left, and the fetch limit bounds what the call spends.
    @Test
    void aFetchGoesBeforeTheDaysFirstAnswer() {
        assertThat(reserveOf20.allowsAFetch()).isTrue();
    }

    @Test
    void aFetchGoesWithTheReserveLeftAndNotWithLess() {
        left = Optional.of(new BigDecimal("20"));
        assertThat(reserveOf20.allowsAFetch()).isTrue();

        left = Optional.of(new BigDecimal("19.99"));
        assertThat(reserveOf20.allowsAFetch()).isFalse();
    }

    // A call can cost more than was left, and Spoonacular then refuses the next one.
    @Test
    void aReserveOfZeroStopsAFetchOnlyOnceTheQuotaIsOverspent() {
        final QuotaReserve noReserve = new QuotaReserve(BigDecimal.ZERO, () -> left);

        left = Optional.of(BigDecimal.ZERO);
        assertThat(noReserve.allowsAFetch()).isTrue();

        left = Optional.of(new BigDecimal("-0.5"));
        assertThat(noReserve.allowsAFetch()).isFalse();
    }

    // A login page that keeps loading below the reserve adds one line to the log, not one per request; a later stretch adds one of its own.
    @Test
    void aStretchOfStopsLogsOnce(CapturedOutput output) {
        left = Optional.of(new BigDecimal("12.5"));
        reserveOf20.allowsAFetch();
        reserveOf20.allowsAFetch();
        reserveOf20.allowsAFetch();
        assertThat(output).containsOnlyOnce("Spoonacular has 12.5 points of today's quota left, fewer than the reserve of 20;");

        left = Optional.of(new BigDecimal("40"));
        reserveOf20.allowsAFetch();
        left = Optional.of(new BigDecimal("3.5"));
        reserveOf20.allowsAFetch();
        reserveOf20.allowsAFetch();
        assertThat(output).containsOnlyOnce("Spoonacular has 3.5 points of today's quota left, fewer than the reserve of 20;");
    }
}
