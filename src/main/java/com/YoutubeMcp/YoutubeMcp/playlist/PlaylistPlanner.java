package com.YoutubeMcp.YoutubeMcp.playlist;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IllformedLocaleException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Builds a playlist preview from candidates already ranked for the requested topic. */
public final class PlaylistPlanner {

    private static final Set<String> NON_SPECIFIC_LANGUAGES = Set.of("und", "mul", "zxx", "mis");

    private PlaylistPlanner() {
    }

    /**
     * Selects each video at most once in candidate order. Candidates that do not fit
     * are skipped so shorter videos later in the list can fill the remaining time.
     */
    public static Preview preview(Request request, List<Candidate> orderedCandidates) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(orderedCandidates, "orderedCandidates");
        List<PreviewVideo> videos = new ArrayList<>();
        Set<String> selectedIds = new HashSet<>();
        long remainingSeconds = request.targetDurationSeconds();
        int unknownDurations = 0;
        int unknownAudioLanguages = 0;

        for (Candidate candidate : orderedCandidates) {
            Long duration = candidate.durationSeconds();
            String audioLanguage = normalizeLanguage(candidate.audioLanguage());
            boolean hasDuration = duration != null && duration > 0;
            if (!hasDuration) {
                unknownDurations++;
            }
            if (audioLanguage == null) {
                unknownAudioLanguages++;
            }
            if (!hasDuration || duration > request.maxVideoDurationSeconds() || duration > remainingSeconds
                    || !matchesLanguage(request.preferredLanguage(), audioLanguage)
                    || !selectedIds.add(candidate.videoId())) {
                continue;
            }
            videos.add(new PreviewVideo(candidate.videoId(), candidate.title(), duration, audioLanguage));
            remainingSeconds -= duration;
        }

        return new Preview(request, videos, request.targetDurationSeconds() - remainingSeconds,
                remainingSeconds, unknownDurations, unknownAudioLanguages);
    }

    private static boolean matchesLanguage(String preferred, String actual) {
        return preferred == null || actual != null && (actual.equals(preferred) || actual.startsWith(preferred + "-"));
    }

    private static String normalizeLanguage(String tag) {
        if (tag == null || tag.isBlank()) {
            return null;
        }
        try {
            Locale locale = new Locale.Builder().setLanguageTag(tag.strip()).build();
            if (locale.getLanguage().isEmpty() || NON_SPECIFIC_LANGUAGES.contains(locale.getLanguage())) {
                return null;
            }
            return locale.toLanguageTag().toLowerCase(Locale.ROOT);
        } catch (IllformedLocaleException invalidTag) {
            return null;
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.strip();
    }

    public record Request(String title, String targetAccount, String topic, long targetDurationSeconds,
                          long maxVideoDurationSeconds, String preferredLanguage) {
        public Request {
            title = requireText(title, "title");
            targetAccount = requireText(targetAccount, "targetAccount");
            topic = requireText(topic, "topic");
            if (targetDurationSeconds <= 0 || maxVideoDurationSeconds <= 0) {
                throw new IllegalArgumentException("Duration limits must be positive");
            }
            if (preferredLanguage != null && !preferredLanguage.isBlank()) {
                preferredLanguage = normalizeLanguage(preferredLanguage);
                if (preferredLanguage == null) {
                    throw new IllegalArgumentException("preferredLanguage must be a specific BCP 47 language tag");
                }
            } else {
                preferredLanguage = null;
            }
        }
    }

    /** Audio language comes from YouTube's defaultAudioLanguage field when available. */
    public record Candidate(String videoId, String title, Long durationSeconds, String audioLanguage) {
        public Candidate {
            videoId = requireText(videoId, "videoId");
            title = requireText(title, "video title");
        }
    }

    public record PreviewVideo(String videoId, String title, long durationSeconds, String audioLanguage) {
    }

    public record Preview(Request request, List<PreviewVideo> videos, long totalDurationSeconds, long shortfallSeconds,
                          int candidatesWithUnknownDuration, int candidatesWithUnknownAudioLanguage) {
        public Preview {
            videos = List.copyOf(videos);
        }
    }
}
