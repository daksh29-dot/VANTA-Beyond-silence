package com.dakshdeep.bravemusic.data.repository;

import android.graphics.Color;

import androidx.annotation.NonNull;

import java.util.Arrays;
import java.util.List;

public class MediaCatalog {

    public enum ActionType {
        NATIVE_AUDIO,
        NATIVE_VIDEO,
        IN_APP_WEB
    }

    public static class ShowcaseItem {
        @NonNull public final String id;
        @NonNull public final String title;
        @NonNull public final String subtitle;
        @NonNull public final String sourceLabel;
        @NonNull public final String category; // "music", "video", "live"
        @NonNull public final String uri;
        @NonNull public final ActionType actionType;
        public final int colorStart;
        public final int colorEnd;
        public final int progressPercent;

        public ShowcaseItem(@NonNull String id, @NonNull String title, @NonNull String subtitle,
                            @NonNull String sourceLabel, @NonNull String category,
                            @NonNull String uri, @NonNull ActionType actionType,
                            int colorStart, int colorEnd, int progressPercent) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.sourceLabel = sourceLabel;
            this.category = category;
            this.uri = uri;
            this.actionType = actionType;
            this.colorStart = colorStart;
            this.colorEnd = colorEnd;
            this.progressPercent = progressPercent;
        }
    }

    public static class ServiceInfo {
        @NonNull public final String key;
        @NonNull public final String name;
        @NonNull public final String subtitle;
        @NonNull public final String url;
        public final int badgeColor;
        public final boolean defaultConnected;
        public final boolean hasToggle;

        public ServiceInfo(@NonNull String key, @NonNull String name, @NonNull String subtitle,
                           @NonNull String url, int badgeColor, boolean defaultConnected, boolean hasToggle) {
            this.key = key;
            this.name = name;
            this.subtitle = subtitle;
            this.url = url;
            this.badgeColor = badgeColor;
            this.defaultConnected = defaultConnected;
            this.hasToggle = hasToggle;
        }
    }

    public static List<ServiceInfo> getServices() {
        return Arrays.asList(
                new ServiceInfo("spotify", "Spotify", "External Session Sync",
                        "https://open.spotify.com/", Color.parseColor("#1ED760"), true, true),
                new ServiceInfo("ytm", "YouTube Music", "In-App Web & Audio",
                        "https://music.youtube.com/", Color.parseColor("#FF0000"), true, true),
                new ServiceInfo("soundcloud", "SoundCloud", "In-App Web Discovery",
                        "https://soundcloud.com/", Color.parseColor("#FF5500"), true, true),
                new ServiceInfo("jamendo", "Jamendo", "Free Indie Streams",
                        "https://www.jamendo.com/start", Color.parseColor("#00A8E1"), true, true),
                new ServiceInfo("apple", "Apple Music", "Web / External Sync",
                        "https://music.apple.com/", Color.parseColor("#FA243C"), false, false),
                new ServiceInfo("youtube", "YouTube", "In-App Video Player",
                        "https://m.youtube.com/", Color.parseColor("#FF0000"), false, false)
        );
    }

    public static List<ShowcaseItem> getContinueItems() {
        return Arrays.asList(
                new ShowcaseItem(
                        "cont_1",
                        "The Quantum Edge • Big Buck Bunny",
                        "Blender Studio • HD",
                        "Native Video",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#1E3A5F"),
                        Color.parseColor("#0B1220"),
                        68
                ),
                new ShowcaseItem(
                        "cont_2",
                        "Midnight Echoes • Nightride FM",
                        "Synthwave Radio",
                        "Native Stream",
                        "music",
                        "https://stream.nightride.fm/nightride.m4a",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#3B1D5E"),
                        Color.parseColor("#120A24"),
                        42
                ),
                new ShowcaseItem(
                        "cont_3",
                        "Sintel • Short Film",
                        "Blender Open Movie",
                        "Native Video",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#134E4A"),
                        Color.parseColor("#081C1B"),
                        25
                )
        );
    }

    public static List<ShowcaseItem> getTrendingItems() {
        return Arrays.asList(
                new ShowcaseItem(
                        "tr_1",
                        "Nightride FM",
                        "via Native Stream",
                        "Native Stream",
                        "music",
                        "https://stream.nightride.fm/nightride.m4a",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#312E81"),
                        Color.parseColor("#0F172A"),
                        0
                ),
                new ShowcaseItem(
                        "tr_2",
                        "Radio Paradise",
                        "via Lossless Mix",
                        "Native Stream",
                        "live",
                        "https://stream.radioparadise.com/aac-320",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#065F46"),
                        Color.parseColor("#091916"),
                        0
                ),
                new ShowcaseItem(
                        "tr_3",
                        "Tears of Steel",
                        "via Native Video",
                        "Native Video",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#7C2D12"),
                        Color.parseColor("#1C0F0A"),
                        0
                ),
                new ShowcaseItem(
                        "tr_4",
                        "YouTube Music",
                        "via In-App Web",
                        "In-App Web",
                        "music",
                        "https://music.youtube.com/",
                        ActionType.IN_APP_WEB,
                        Color.parseColor("#991B1B"),
                        Color.parseColor("#1F0909"),
                        0
                ),
                new ShowcaseItem(
                        "tr_5",
                        "Groove Salad",
                        "via SomaFM Live",
                        "Live Radio",
                        "live",
                        "https://ice1.somafm.com/groovesalad-128-mp3",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#155E75"),
                        Color.parseColor("#081C24"),
                        0
                )
        );
    }

    public static List<ShowcaseItem> getPersonalizedMixes() {
        return Arrays.asList(
                new ShowcaseItem(
                        "mix_1",
                        "Ambient & Chill",
                        "SomaFM Groove Salad",
                        "Live Mix",
                        "music",
                        "https://ice1.somafm.com/groovesalad-128-mp3",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#6D28D9"),
                        Color.parseColor("#1E1B4B"),
                        0
                ),
                new ShowcaseItem(
                        "mix_2",
                        "Mellow Acoustic",
                        "Radio Paradise Mellow",
                        "Live Mix",
                        "music",
                        "https://stream.radioparadise.com/mellow-320",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#0284C7"),
                        Color.parseColor("#0C2438"),
                        0
                ),
                new ShowcaseItem(
                        "mix_3",
                        "Deep Space Drone",
                        "SomaFM Drone Zone",
                        "Live Mix",
                        "live",
                        "https://ice1.somafm.com/dronezone-128-mp3",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#0D9488"),
                        Color.parseColor("#0B2624"),
                        0
                ),
                new ShowcaseItem(
                        "mix_4",
                        "Indie Discovery",
                        "Jamendo Web Radio",
                        "In-App Web",
                        "music",
                        "https://www.jamendo.com/start",
                        ActionType.IN_APP_WEB,
                        Color.parseColor("#DB2777"),
                        Color.parseColor("#3B0A22"),
                        0
                )
        );
    }

    public static List<ShowcaseItem> getFeaturedVideos() {
        return Arrays.asList(
                new ShowcaseItem(
                        "vid_hero_1",
                        "The Quantum Edge",
                        "Sci-Fi Showcase • Tears of Steel (HD)",
                        "Watch Native HD",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#1E293B"),
                        Color.parseColor("#090D16"),
                        0
                ),
                new ShowcaseItem(
                        "vid_hero_2",
                        "Sintel: The Dragon Quest",
                        "Animated Feature • Native PiP Ready",
                        "Watch Native HD",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#31102F"),
                        Color.parseColor("#0E0812"),
                        0
                ),
                new ShowcaseItem(
                        "vid_hero_3",
                        "Big Buck Bunny",
                        "Open Cinema • 1080p Stream",
                        "Watch Native HD",
                        "video",
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                        ActionType.NATIVE_VIDEO,
                        Color.parseColor("#0F3D3E"),
                        Color.parseColor("#081415"),
                        0
                ),
                new ShowcaseItem(
                        "vid_hero_4",
                        "YouTube Video Hub",
                        "Browse & watch directly inside app",
                        "Watch In-App",
                        "video",
                        "https://m.youtube.com/",
                        ActionType.IN_APP_WEB,
                        Color.parseColor("#5C1212"),
                        Color.parseColor("#140808"),
                        0
                )
        );
    }

    public static List<ShowcaseItem> getLiveStreams() {
        return Arrays.asList(
                new ShowcaseItem(
                        "live_1",
                        "Radio Paradise Live",
                        "Eclectic 320kbps AAC Stream",
                        "Live Audio",
                        "live",
                        "https://stream.radioparadise.com/aac-320",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#065F46"),
                        Color.parseColor("#071612"),
                        0
                ),
                new ShowcaseItem(
                        "live_2",
                        "Nightride Synthwave",
                        "24/7 Retrowave & Outrun",
                        "Live Audio",
                        "live",
                        "https://stream.nightride.fm/nightride.m4a",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#5B21B6"),
                        Color.parseColor("#150A2B"),
                        0
                ),
                new ShowcaseItem(
                        "live_3",
                        "SomaFM Defcon",
                        "Electronic & Ambient Beats",
                        "Live Audio",
                        "live",
                        "https://ice1.somafm.com/defcon-128-mp3",
                        ActionType.NATIVE_AUDIO,
                        Color.parseColor("#9A3412"),
                        Color.parseColor("#1C0B06"),
                        0
                )
        );
    }
}
