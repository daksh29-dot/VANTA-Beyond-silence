package com.dakshdeep.bravemusic.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dakshdeep.bravemusic.R;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArtworkLoader {

    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(48);
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void loadInto(@NonNull Context context, @Nullable String uriString, @NonNull ImageView target) {
        if (uriString == null || uriString.trim().isEmpty()) {
            target.setTag(null);
            target.setImageResource(R.drawable.ic_music_note);
            return;
        }

        target.setTag(uriString);
        Bitmap cached = CACHE.get(uriString);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }

        target.setImageResource(R.drawable.ic_music_note);
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            Bitmap loaded = null;
            try (InputStream is = app.getContentResolver().openInputStream(Uri.parse(uriString))) {
                if (is != null) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 4;
                    loaded = BitmapFactory.decodeStream(is, null, opts);
                }
            } catch (Exception ignored) {
            }

            if (loaded != null) {
                CACHE.put(uriString, loaded);
                final Bitmap finalBmp = loaded;
                MAIN.post(() -> {
                    if (uriString.equals(target.getTag())) {
                        target.setImageBitmap(finalBmp);
                    }
                });
            }
        });
    }
}
