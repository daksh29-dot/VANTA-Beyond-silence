package com.dakshdeep.bravemusic.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

public class PreferenceManager {
    private static final String PREF_NAME = "bravemusic_prefs";
    private static final String KEY_ONBOARDING_DONE = "onboarding_completed";
    private static final String KEY_DYNAMIC_THEME = "dynamic_theme_enabled";
    private static final String KEY_DEFAULTS_SEEDED = "defaults_seeded_v2";
    private static final String KEY_BROWSER_HISTORY_ENABLED = "browser_history_enabled";
    private static final String KEY_LAST_WEB_URL = "last_web_url";

    // Connected Services & Cross-App Sync Settings (Screen 4)
    private static final String KEY_SYNC_PLAYLISTS = "sync_playlist_options";
    private static final String KEY_STREAM_QUALITY = "stream_quality";
    private static final String KEY_CONN_PREFIX = "conn_enabled_";

    private final SharedPreferences prefs;

    public PreferenceManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingCompleted() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingCompleted(boolean completed) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply();
    }

    public boolean isDynamicThemeEnabled() {
        return prefs.getBoolean(KEY_DYNAMIC_THEME, true);
    }

    public void setDynamicThemeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DYNAMIC_THEME, enabled).apply();
    }

    public boolean isDefaultsSeeded() {
        return prefs.getBoolean(KEY_DEFAULTS_SEEDED, false);
    }

    public void setDefaultsSeeded(boolean seeded) {
        prefs.edit().putBoolean(KEY_DEFAULTS_SEEDED, seeded).apply();
    }

    public boolean isBrowserHistoryEnabled() {
        return prefs.getBoolean(KEY_BROWSER_HISTORY_ENABLED, true);
    }

    public void setBrowserHistoryEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BROWSER_HISTORY_ENABLED, enabled).apply();
    }

    @NonNull
    public String getLastWebUrl() {
        return prefs.getString(KEY_LAST_WEB_URL, "https://music.youtube.com/");
    }

    public void setLastWebUrl(@NonNull String url) {
        prefs.edit().putString(KEY_LAST_WEB_URL, url).apply();
    }

    public boolean isSyncPlaylistsEnabled() {
        return prefs.getBoolean(KEY_SYNC_PLAYLISTS, true);
    }

    public void setSyncPlaylistsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SYNC_PLAYLISTS, enabled).apply();
    }

    @NonNull
    public String getStreamQuality() {
        return prefs.getString(KEY_STREAM_QUALITY, "Ultra HD / Lossless Audio");
    }

    public void setStreamQuality(@NonNull String quality) {
        prefs.edit().putString(KEY_STREAM_QUALITY, quality).apply();
    }

    public boolean isServiceConnected(@NonNull String serviceKey, boolean defaultValue) {
        return prefs.getBoolean(KEY_CONN_PREFIX + serviceKey, defaultValue);
    }

    public void setServiceConnected(@NonNull String serviceKey, boolean connected) {
        prefs.edit().putBoolean(KEY_CONN_PREFIX + serviceKey, connected).apply();
    }
}
