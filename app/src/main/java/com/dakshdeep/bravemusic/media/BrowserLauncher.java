package com.dakshdeep.bravemusic.media;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class BrowserLauncher {

    public static final String YOUTUBE_MUSIC_URL = "https://music.youtube.com/";

    public static final List<String> SUPPORTED_BRAVE_PACKAGES = Collections.unmodifiableList(
            Arrays.asList(
                    "com.brave.browser",
                    "com.brave.browser_beta",
                    "com.brave.browser_nightly"
            )
    );

    @Nullable
    public static String findInstalledBravePackage(@NonNull Context context) {
        PackageManager pm = context.getPackageManager();
        for (String pkg : SUPPORTED_BRAVE_PACKAGES) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return null;
    }

    public static boolean isBraveInstalled(@NonNull Context context) {
        return findInstalledBravePackage(context) != null;
    }

    public static void openYouTubeMusic(@NonNull Context context) {
        Uri uri = Uri.parse(YOUTUBE_MUSIC_URL);
        String bravePkg = findInstalledBravePackage(context);

        if (bravePkg != null) {
            Intent braveIntent = new Intent(Intent.ACTION_VIEW, uri);
            braveIntent.setPackage(bravePkg);
            braveIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(braveIntent);
                return;
            } catch (ActivityNotFoundException ignored) {
            }
        }

        // Fallback to generic browser (FR-008)
        Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, uri);
        fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            Toast.makeText(context, "Brave not found; opening in default browser.", Toast.LENGTH_SHORT).show();
            context.startActivity(fallbackIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "No browser available to open YouTube Music.", Toast.LENGTH_LONG).show();
        }
    }
}
