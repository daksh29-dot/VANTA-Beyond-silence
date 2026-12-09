package com.dakshdeep.bravemusic.ui.video;

import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import com.dakshdeep.bravemusic.databinding.ActivityNativeVideoBinding;

public class NativeVideoActivity extends AppCompatActivity {

    public static final String EXTRA_URI = "video_uri";
    public static final String EXTRA_TITLE = "video_title";

    private ActivityNativeVideoBinding binding;
    @Nullable private ExoPlayer player;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityNativeVideoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        hideSystemBars();

        String uri = getIntent().getStringExtra(EXTRA_URI);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        binding.tvVideoTitle.setText(title != null ? title : "Video");

        binding.btnVideoBack.setOnClickListener(v -> finish());
        binding.btnVideoPip.setVisibility(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? View.VISIBLE : View.GONE);
        binding.btnVideoPip.setOnClickListener(v -> enterPip());

        if (uri == null || uri.trim().isEmpty()) {
            Toast.makeText(this, "No video source provided", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        player = new ExoPlayer.Builder(this).build();
        binding.videoPlayerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                Toast.makeText(
                        NativeVideoActivity.this,
                        "Video playback error: " + (error.getMessage() != null ? error.getMessage() : "Unsupported format"),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
        player.setMediaItem(MediaItem.fromUri(Uri.parse(uri)));
        player.prepare();
        player.play();
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9))
                    .build();
            enterPictureInPictureMode(params);
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, @NonNull Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        binding.videoTopBar.setVisibility(isInPictureInPictureMode ? View.GONE : View.VISIBLE);
        binding.videoPlayerView.setUseController(!isInPictureInPictureMode);
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), binding.getRoot());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null && !isInPictureInPictureMode()) {
            player.pause();
        }
    }

    @Override
    protected void onDestroy() {
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
