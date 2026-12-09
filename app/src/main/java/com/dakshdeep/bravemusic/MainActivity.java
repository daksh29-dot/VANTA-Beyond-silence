package com.dakshdeep.bravemusic;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.MediaCatalog;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.ActivityMainBinding;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.playback.SourceRouter;
import com.dakshdeep.bravemusic.ui.browser.BrowserFragment;
import com.dakshdeep.bravemusic.ui.connections.ConnectionsFragment;
import com.dakshdeep.bravemusic.ui.home.HomeFragment;
import com.dakshdeep.bravemusic.ui.library.LibraryFragment;
import com.dakshdeep.bravemusic.ui.onboarding.OnboardingFragment;
import com.dakshdeep.bravemusic.ui.player.PlayerFragment;
import com.dakshdeep.bravemusic.ui.profile.ProfileFragment;
import com.dakshdeep.bravemusic.ui.settings.SettingsFragment;
import com.dakshdeep.bravemusic.ui.video.NativeVideoActivity;
import com.dakshdeep.bravemusic.ui.video.VideoFragment;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;

public class MainActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_TAB = "selected_tab_id";
    private static final String TAG_HOME = "tab_home";
    private static final String TAG_MUSIC = "tab_music";
    private static final String TAG_VIDEO = "tab_video";
    private static final String TAG_CONNECTIONS = "tab_connections";
    private static final String TAG_PROFILE = "tab_profile";
    private static final String TAG_BROWSER = "overlay_browser";

    private ActivityMainBinding binding;
    private PlaybackCoordinator coordinator;
    private PreferenceManager preferenceManager;
    private int selectedTabId = R.id.nav_home;
    private boolean suppressNavSelection = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        LibraryRepository.getInstance(this);
        coordinator = PlaybackCoordinator.getInstance(this);
        coordinator.getNativePlayer().ensureConnected(null);
        preferenceManager = new PreferenceManager(this);

        if (savedInstanceState != null) {
            selectedTabId = savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_home);
        }

        applyBottomDockInsets();
        setupNavigation();
        setupMiniPlayer();
        observePlayback();

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncChromeVisibility);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentStarted(@NonNull FragmentManager fm, @NonNull Fragment f) {
                        syncChromeVisibility();
                    }
                },
                false
        );

        if (savedInstanceState == null) {
            if (!preferenceManager.isOnboardingCompleted()) {
                showOnboarding();
            } else {
                selectedTabId = R.id.nav_home;
                switchToMainTab(R.id.nav_home);
            }
        } else {
            suppressNavSelection = true;
            binding.bottomNav.setSelectedItemId(selectedTabId);
            suppressNavSelection = false;
            syncChromeVisibility();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_TAB, selectedTabId);
    }

    @Override
    protected void onResume() {
        super.onResume();
        coordinator.getExternalSessionRepo().checkPermissionAndRefresh();
    }

    private void applyBottomDockInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavContainer, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bars.bottom);
            return insets;
        });
    }

    private void setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener(item -> {
            if (suppressNavSelection) {
                return true;
            }
            int id = item.getItemId();
            if (id == R.id.nav_home || id == R.id.nav_music || id == R.id.nav_video
                    || id == R.id.nav_connections || id == R.id.nav_profile) {
                switchToMainTab(id);
                return true;
            }
            return false;
        });

        binding.bottomNav.setOnItemReselectedListener(item -> {
            if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        });
    }

    public void navigateToTab(@IdRes int tabId) {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        binding.bottomNav.setSelectedItemId(tabId);
    }

    public void launchShowcaseItem(@NonNull MediaCatalog.ShowcaseItem item) {
        switch (item.actionType) {
            case NATIVE_VIDEO:
                Intent intent = new Intent(this, NativeVideoActivity.class);
                intent.putExtra(NativeVideoActivity.EXTRA_URI, item.uri);
                intent.putExtra(NativeVideoActivity.EXTRA_TITLE, item.title);
                startActivity(intent);
                break;
            case NATIVE_AUDIO:
                coordinator.playDirectStream(item.uri, item.title);
                openFullPlayer();
                break;
            case IN_APP_WEB:
            default:
                openInAppBrowser(item.uri);
                break;
        }
    }

    public void openInAppBrowser(@NonNull String url) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment existing = fm.findFragmentByTag(TAG_BROWSER);
        if (existing instanceof BrowserFragment) {
            ((BrowserFragment) existing).loadInput(url);
            if (!existing.isVisible()) {
                fm.beginTransaction()
                        .show(existing)
                        .addToBackStack("browser")
                        .commit();
            }
            return;
        }
        fm.beginTransaction()
                .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                )
                .add(R.id.fragment_container, BrowserFragment.newInstance(url), TAG_BROWSER)
                .addToBackStack("browser")
                .commit();
    }

    public void clearBrowserSession() {
        Fragment f = getSupportFragmentManager().findFragmentByTag(TAG_BROWSER);
        if (f instanceof BrowserFragment) {
            ((BrowserFragment) f).clearBrowserSessionData();
        }
    }

    public void showPlayStreamDialog() {
        EditText input = new EditText(this);
        input.setHint("https://example.com/song.mp3 or video.mp4");
        input.setPadding(48, 32, 48, 16);

        new AlertDialog.Builder(this)
                .setTitle("Play Direct Stream URL")
                .setMessage("Enter a direct audio/video URL (MP3, M4A, FLAC, M3U8, MP4) or any website URL to open in-app.")
                .setView(input)
                .setPositiveButton("Play", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    if (raw.isEmpty()) return;
                    if (SourceRouter.isDirectVideoUrl(raw)) {
                        Intent intent = new Intent(this, NativeVideoActivity.class);
                        intent.putExtra(NativeVideoActivity.EXTRA_URI, raw);
                        intent.putExtra(NativeVideoActivity.EXTRA_TITLE, "Direct Video Stream");
                        startActivity(intent);
                    } else if (SourceRouter.classifyInput(raw) == PlaybackSource.Type.DIRECT_STREAM) {
                        coordinator.playDirectStream(raw, "Direct Stream");
                        openFullPlayer();
                    } else {
                        openInAppBrowser(SourceRouter.normalizeUrlOrSearch(raw));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupMiniPlayer() {
        binding.miniPlayerContainer.setOnClickListener(v -> {
            NowPlaying np = coordinator.getNowPlaying().getValue();
            if (np != null && np.isActive && np.sourceType == PlaybackSource.Type.WEB) {
                openInAppBrowser(np.mediaUri.isEmpty() ? preferenceManager.getLastWebUrl() : np.mediaUri);
            } else {
                openFullPlayer();
            }
        });
        binding.btnMiniPlayPause.setOnClickListener(v -> coordinator.togglePlayPause());
        binding.btnMiniNext.setOnClickListener(v -> coordinator.skipToNext());
    }

    private void observePlayback() {
        coordinator.getNowPlaying().observe(this, this::updateMiniPlayer);
    }

    private void syncChromeVisibility() {
        updateMiniPlayer(coordinator.getNowPlaying().getValue());
    }

    private void updateMiniPlayer(@Nullable NowPlaying np) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment top = fm.findFragmentById(R.id.fragment_container);
        boolean isOverlay = top != null
                && top.isVisible()
                && ((top instanceof PlayerFragment)
                || (top instanceof OnboardingFragment)
                || (top instanceof SettingsFragment)
                || (top instanceof BrowserFragment));

        binding.bottomNavContainer.setVisibility(
                (top instanceof PlayerFragment || top instanceof OnboardingFragment) && top.isVisible()
                        ? View.GONE
                        : View.VISIBLE
        );

        boolean hideMiniForBrowser = top instanceof BrowserFragment && top.isVisible();
        if (np == null || !np.isActive || (top != null && top.isVisible() && (top instanceof PlayerFragment || top instanceof OnboardingFragment)) || hideMiniForBrowser) {
            binding.miniPlayerContainer.setVisibility(View.GONE);
            return;
        }

        binding.miniPlayerContainer.setVisibility(View.VISIBLE);
        binding.tvMiniTitle.setText(np.title);
        binding.tvMiniArtist.setText(np.artist);
        binding.tvMiniSourceBadge.setText(np.sourceLabel);

        if (np.artwork != null) {
            binding.ivMiniArtwork.setImageBitmap(np.artwork);
        } else if (!np.artworkUri.isEmpty()) {
            ArtworkLoader.loadInto(this, np.artworkUri, binding.ivMiniArtwork);
        } else {
            binding.ivMiniArtwork.setImageResource(
                    np.sourceType == PlaybackSource.Type.WEB ? R.drawable.ic_web : R.drawable.ic_music_note
            );
        }

        binding.btnMiniPlayPause.setImageResource(
                np.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play
        );
        binding.btnMiniPlayPause.setEnabled(np.isPlaying() ? np.canPause : np.canPlay);
        binding.btnMiniNext.setVisibility(np.canSkipNext ? View.VISIBLE : View.GONE);
    }

    public void showOnboarding() {
        binding.bottomNavContainer.setVisibility(View.GONE);
        binding.miniPlayerContainer.setVisibility(View.GONE);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, new OnboardingFragment())
                .commit();
    }

    public void completeOnboarding() {
        preferenceManager.setOnboardingCompleted(true);
        selectedTabId = R.id.nav_home;
        suppressNavSelection = true;
        binding.bottomNav.setSelectedItemId(R.id.nav_home);
        suppressNavSelection = false;
        switchToMainTab(R.id.nav_home);
    }

    public void openFullPlayer() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (current instanceof PlayerFragment) return;

        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                )
                .add(R.id.fragment_container, new PlayerFragment())
                .addToBackStack("player")
                .commit();
    }

    public void openSettings() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (current instanceof SettingsFragment) return;

        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                )
                .add(R.id.fragment_container, new SettingsFragment())
                .addToBackStack("settings")
                .commit();
    }

    private void switchToMainTab(@IdRes int tabId) {
        selectedTabId = tabId;
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        Fragment active = fm.findFragmentById(R.id.fragment_container);
        FragmentTransaction tx = fm.beginTransaction();
        if (active instanceof OnboardingFragment) {
            tx.remove(active);
        }

        String targetTag = tagForTab(tabId);
        String[] allTags = {TAG_HOME, TAG_MUSIC, TAG_VIDEO, TAG_CONNECTIONS, TAG_PROFILE};
        for (String tag : allTags) {
            Fragment f = fm.findFragmentByTag(tag);
            if (f != null && !tag.equals(targetTag)) {
                tx.hide(f);
            }
        }

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            target = createTabFragment(tabId);
            tx.add(R.id.fragment_container, target, targetTag);
        } else {
            tx.show(target);
        }

        tx.commit();
        binding.fragmentContainer.post(this::syncChromeVisibility);
    }

    @NonNull
    private String tagForTab(@IdRes int tabId) {
        if (tabId == R.id.nav_music) return TAG_MUSIC;
        if (tabId == R.id.nav_video) return TAG_VIDEO;
        if (tabId == R.id.nav_connections) return TAG_CONNECTIONS;
        if (tabId == R.id.nav_profile) return TAG_PROFILE;
        return TAG_HOME;
    }

    @NonNull
    private Fragment createTabFragment(@IdRes int tabId) {
        if (tabId == R.id.nav_music) return new LibraryFragment();
        if (tabId == R.id.nav_video) return new VideoFragment();
        if (tabId == R.id.nav_connections) return new ConnectionsFragment();
        if (tabId == R.id.nav_profile) return new ProfileFragment();
        return new HomeFragment();
    }
}
