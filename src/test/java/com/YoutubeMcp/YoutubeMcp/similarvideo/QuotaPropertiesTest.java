package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuotaPropertiesTest {

    @Test
    void defaultsToTenThousandUnits() {
        assertThat(new QuotaProperties(null).dailyBudget()).isEqualTo(10_000);
    }

    @Test
    void keepsAConfiguredBudget() {
        assertThat(new QuotaProperties(2_500).dailyBudget()).isEqualTo(2_500);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsANonPositiveBudget(int budget) {
        assertThatThrownBy(() -> new QuotaProperties(budget))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("daily-budget");
    }
}
