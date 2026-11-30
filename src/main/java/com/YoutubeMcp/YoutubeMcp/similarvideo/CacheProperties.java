package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How long YouTube answers are kept ({@code youtube.cache.*}). Invalid values stop startup.
 *
 * @param ttl how long video metadata and search results are kept: more than zero and at most
 *            {@value #MAX_TTL_HOURS} hours (SRS 6.1); default 6 hours
 * @param unavailableTtl how long a video YouTube reported as unavailable is remembered, so asking
 *                       again costs nothing; more than zero and no longer than {@code ttl}; default
 *                       30 minutes, short because a private video can become public again
 */
@ConfigurationProperties("youtube.cache")
public record CacheProperties(Duration ttl, Duration unavailableTtl) {

    static final long MAX_TTL_HOURS = 24;
    static final Duration MAX_TTL = Duration.ofHours(MAX_TTL_HOURS);
    static final Duration DEFAULT_TTL = Duration.ofHours(6);
    static final Duration DEFAULT_UNAVAILABLE_TTL = Duration.ofMinutes(30);

    public CacheProperties {
        ttl = ttl == null ? DEFAULT_TTL : ttl;
        unavailableTtl = unavailableTtl == null ? min(DEFAULT_UNAVAILABLE_TTL, ttl) : unavailableTtl;
        if (ttl.isNegative() || ttl.isZero() || ttl.compareTo(MAX_TTL) > 0) {
            throw new IllegalArgumentException("youtube.cache.ttl must be more than 0 and at most 24 hours, but is " + ttl);
        }
        if (unavailableTtl.isNegative() || unavailableTtl.isZero() || unavailableTtl.compareTo(ttl) > 0) {
            throw new IllegalArgumentException(
                    "youtube.cache.unavailable-ttl must be more than 0 and at most youtube.cache.ttl, but is " + unavailableTtl);
        }
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
