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
}
