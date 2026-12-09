package com.dakshdeep.bravemusic.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.palette.graphics.Palette;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThemePaletteExtractor {

    public interface PaletteCallback {
        void onAccentReady(@ColorInt int accentColor, @ColorInt int backgroundTint);
    }

    public interface BlurCallback {
        void onBlurReady(@Nullable Bitmap blurred);
    }

    public static final int DEFAULT_ACCENT = Color.parseColor("#1ED760");
    public static final int DEFAULT_BG = Color.parseColor("#090B0A");

    private static final ExecutorService BLUR_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static void extractAccentAsync(@Nullable Bitmap artwork, boolean dynamicEnabled, @NonNull PaletteCallback callback) {
        if (!dynamicEnabled || artwork == null || artwork.isRecycled()) {
            callback.onAccentReady(DEFAULT_ACCENT, DEFAULT_BG);
            return;
        }

        Palette.from(artwork).generate(palette -> {
            if (palette == null) {
                callback.onAccentReady(DEFAULT_ACCENT, DEFAULT_BG);
                return;
            }

            int vibrant = palette.getVibrantColor(
                    palette.getLightVibrantColor(
                            palette.getMutedColor(DEFAULT_ACCENT)
                    )
            );

            if (ColorUtils.calculateLuminance(vibrant) < 0.15) {
                vibrant = ColorUtils.blendARGB(vibrant, Color.WHITE, 0.35f);
            }

            int darkSurface = ColorUtils.blendARGB(DEFAULT_BG, vibrant, 0.22f);
            callback.onAccentReady(vibrant, darkSurface);
        });
    }

    public static void createBlurredBackgroundAsync(@Nullable Bitmap source, @NonNull BlurCallback callback) {
        if (source == null || source.isRecycled()) {
            callback.onBlurReady(null);
            return;
        }
        BLUR_EXECUTOR.execute(() -> {
            Bitmap result = null;
            try {
                // Downsample aggressively then run fast box blur off main thread
                int targetW = 72;
                int targetH = Math.max(1, (int) ((float) source.getHeight() / Math.max(1, source.getWidth()) * targetW));
                Bitmap small = Bitmap.createScaledBitmap(source, targetW, targetH, true);
                result = fastBoxBlur(small, 6);
                if (small != result && !small.isRecycled()) {
                    small.recycle();
                }
            } catch (Exception ignored) {
            }
            final Bitmap finalResult = result;
            MAIN_HANDLER.post(() -> callback.onBlurReady(finalResult));
        });
    }

    private static Bitmap fastBoxBlur(Bitmap src, int radius) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] pix = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);

        int[] tmp = new int[w * h];
        int div = radius * 2 + 1;

        for (int pass = 0; pass < 2; pass++) {
            for (int y = 0; y < h; y++) {
                int rSum = 0, gSum = 0, bSum = 0;
                for (int i = -radius; i <= radius; i++) {
                    int x = Math.max(0, Math.min(w - 1, i));
                    int c = pix[y * w + x];
                    rSum += (c >> 16) & 0xFF;
                    gSum += (c >> 8) & 0xFF;
                    bSum += c & 0xFF;
                }
                for (int x = 0; x < w; x++) {
                    tmp[y * w + x] = 0xFF000000
                            | ((rSum / div) << 16)
                            | ((gSum / div) << 8)
                            | (bSum / div);
                    int xOut = Math.max(0, x - radius);
                    int xIn = Math.min(w - 1, x + radius + 1);
                    int cOut = pix[y * w + xOut];
                    int cIn = pix[y * w + xIn];
                    rSum += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                    gSum += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                    bSum += (cIn & 0xFF) - (cOut & 0xFF);
                }
            }
            for (int x = 0; x < w; x++) {
                int rSum = 0, gSum = 0, bSum = 0;
                for (int i = -radius; i <= radius; i++) {
                    int y = Math.max(0, Math.min(h - 1, i));
                    int c = tmp[y * w + x];
                    rSum += (c >> 16) & 0xFF;
                    gSum += (c >> 8) & 0xFF;
                    bSum += c & 0xFF;
                }
                for (int y = 0; y < h; y++) {
                    pix[y * w + x] = 0xFF000000
                            | ((rSum / div) << 16)
                            | ((gSum / div) << 8)
                            | (bSum / div);
                    int yOut = Math.max(0, y - radius);
                    int yIn = Math.min(h - 1, y + radius + 1);
                    int cOut = tmp[yOut * w + x];
                    int cIn = tmp[yIn * w + x];
                    rSum += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                    gSum += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                    bSum += (cIn & 0xFF) - (cOut & 0xFF);
                }
            }
        }

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        // Apply subtle dark scrim directly
        Canvas canvas = new Canvas(out);
        Paint p = new Paint();
        p.setColor(0x66000000);
        canvas.drawRect(0, 0, w, h, p);
        return out;
    }

    public static String formatDuration(long ms) {
        if (ms <= 0) return "0:00";
        long totalSeconds = ms / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds);
    }
}
