package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuotaEstimatorTest {

    @ParameterizedTest
    @CsvSource({
            "1, 101",
            "10, 101",
            "50, 101",
            "51, 102",
            "100, 102",
            "101, 103"
    })
    void discoveryIsOneSearchPlusOneFetchPerBatchOfFifty(int candidates, int expected) {
        assertThat(QuotaEstimator.estimateCandidateDiscovery(candidates)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "10, 102",
            "50, 102"
    })
    void wholeRequestAddsTheSourceVideoFetch(int candidates, int expected) {
        assertThat(QuotaEstimator.estimateSimilarVideoRequest(candidates)).isEqualTo(expected);
    }
}
