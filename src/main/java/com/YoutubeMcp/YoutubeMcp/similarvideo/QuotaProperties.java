package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Local daily quota budget, default 10,000 units (the standard YouTube Data API allowance). */
@ConfigurationProperties("youtube.quota")
public record QuotaProperties(Integer dailyBudget) {

    static final int DEFAULT_DAILY_BUDGET = 10_000;

    public QuotaProperties {
        dailyBudget = dailyBudget == null ? DEFAULT_DAILY_BUDGET : dailyBudget;
        if (dailyBudget <= 0) {
            throw new IllegalArgumentException("youtube.quota.daily-budget must be positive");
        }
    }
}
