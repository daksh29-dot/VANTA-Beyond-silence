package com.dakshdeep.bravemusic.playback;

import android.net.Uri;

import androidx.annotation.NonNull;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class SourceRouter {

    private static final Pattern DOMAIN_LIKE_PATTERN =
            Pattern.compile("^[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(/.*|\\?.*)?$");

    private static final List<String> AUDIO_EXTENSIONS = Arrays.asList(
            ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".flac", ".wav", ".m3u8", ".mpd"
    );

    private static final List<String> VIDEO_EXTENSIONS = Arrays.asList(
            ".mp4", ".mkv", ".webm", ".mov", ".3gp"
    );

    public static PlaybackSource.Type classifyInput(@NonNull String input) {
        String trimmed = input.trim();
        String lower = trimmed.toLowerCase(Locale.US);

        if (lower.startsWith("content://") || lower.startsWith("file://")) {
            return PlaybackSource.Type.LOCAL;
        }

        for (String ext : AUDIO_EXTENSIONS) {
            if (lower.contains(ext)) {
                return PlaybackSource.Type.DIRECT_STREAM;
            }
        }
        for (String ext : VIDEO_EXTENSIONS) {
            if (lower.contains(ext)) {
                return PlaybackSource.Type.DIRECT_STREAM;
            }
        }
        return PlaybackSource.Type.WEB;
    }

    public static boolean isDirectVideoUrl(@NonNull String input) {
        String lower = input.trim().toLowerCase(Locale.US);
        for (String ext : VIDEO_EXTENSIONS) {
            if (lower.contains(ext)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public static String normalizeUrlOrSearch(@NonNull String rawInput) {
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return "https://music.youtube.com/";
        }

        if (trimmed.startsWith("https://")) {
            return trimmed;
        }
        if (trimmed.startsWith("http://")) {
            // Upgrade to HTTPS by default per SRS 10.2
            return "https://" + trimmed.substring("http://".length());
        }

        // Check domain-like string without scheme (e.g. "music.youtube.com" or "soundcloud.com/discover")
        if (!trimmed.contains(" ") && DOMAIN_LIKE_PATTERN.matcher(trimmed).matches()) {
            return "https://" + trimmed;
        }

        // Otherwise treat as web search query
        try {
            String encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name());
            return "https://duckduckgo.com/?q=" + encoded;
        } catch (Exception e) {
            return "https://duckduckgo.com/?q=" + trimmed.replace(" ", "+");
        }
    }
}
