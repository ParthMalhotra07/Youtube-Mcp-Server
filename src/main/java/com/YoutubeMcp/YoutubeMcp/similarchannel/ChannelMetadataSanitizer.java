package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.MetadataSanitizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Sanitizes external YouTube channel metadata before scoring or display (NFR-06).
 *
 * <p>Channel titles, descriptions, and topic URLs are untrusted external data: control and
 * invisible characters are stripped, lengths are bounded, and channel IDs must match the
 * canonical {@code UC...} shape because they are used to construct channel URLs.
 */
public final class ChannelMetadataSanitizer {

    static final int MAX_TITLE_LENGTH = 200;
    static final int MAX_DESCRIPTION_LENGTH = 5_000;
    static final int MAX_TOPICS = 20;
    static final int MAX_TOPIC_LENGTH = 200;

    private static final Pattern COUNTRY = Pattern.compile("[A-Za-z]{2}");
    private static final Pattern LANGUAGE = Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}");

    private ChannelMetadataSanitizer() {
    }

    /**
     * @return sanitized {@link ChannelMetadata}, or empty if the channel ID is invalid
     */
    public static Optional<ChannelMetadata> sanitize(ChannelMetadata channel) {
        if (channel == null || !ChannelInputParser.isChannelId(channel.id())) {
            return Optional.empty();
        }
        String title = MetadataSanitizer.clean(channel.title(), MAX_TITLE_LENGTH);
        String description = MetadataSanitizer.clean(channel.description(), MAX_DESCRIPTION_LENGTH);
        List<String> topics = cleanTopics(channel.topicCategories());
        String country = cleanCountry(channel.country());
        String language = cleanLanguage(channel.defaultLanguage());
        Long subs = channel.subscriberCount() != null && channel.subscriberCount() >= 0
                ? channel.subscriberCount() : null;
        Long videos = channel.videoCount() != null && channel.videoCount() >= 0
                ? channel.videoCount() : null;

        return Optional.of(new ChannelMetadata(
                channel.id(),
                title,
                description,
                topics,
                country,
                language,
                subs,
                videos));
    }

    private static List<String> cleanTopics(List<String> topics) {
        if (topics == null || topics.isEmpty()) {
            return List.of();
        }
        List<String> cleaned = new ArrayList<>();
        for (String topic : topics) {
            String value = MetadataSanitizer.clean(topic, MAX_TOPIC_LENGTH);
            if (!value.isEmpty()) {
                cleaned.add(value);
                if (cleaned.size() == MAX_TOPICS) {
                    break;
                }
            }
        }
        return List.copyOf(cleaned);
    }

    private static String cleanCountry(String country) {
        if (country == null) return null;
        String trimmed = country.strip();
        return COUNTRY.matcher(trimmed).matches() ? trimmed : null;
    }

    private static String cleanLanguage(String language) {
        if (language == null) return null;
        String trimmed = language.strip();
        return trimmed.length() <= 35 && LANGUAGE.matcher(trimmed).matches() ? trimmed : null;
    }
}

