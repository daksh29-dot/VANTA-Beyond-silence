package com.dakshdeep.bravemusic;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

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
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.ActivityMainBinding;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.playback.SourceRouter;
import com.dakshdeep.bravemusic.ui.browser.BrowserFragment;
import com.dakshdeep.bravemusic.ui.home.HomeFragment;
import com.dakshdeep.bravemusic.ui.library.LibraryFragment;
import com.dakshdeep.bravemusic.ui.onboarding.OnboardingFragment;
import com.dakshdeep.bravemusic.ui.player.PlayerFragment;
import com.dakshdeep.bravemusic.ui.search.SearchFragment;
import com.dakshdeep.bravemusic.ui.settings.SettingsFragment;
import com.dakshdeep.bravemusic.ui.video.NativeVideoActivity;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;

public class MainActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_TAB = "selected_tab_id";
    private static final String TAG_HOME = "tab_home";
    private static final String TAG_SEARCH = "tab_search";
    private static final String TAG_LIBRARY = "tab_library";
    private static final String TAG_BROWSER = "tab_browser";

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

        // Ensure Room DB + seeded bookmarks initialize immediately
        LibraryRepository.getInstance(this);
        coordinator = PlaybackCoordinator.getInstance(this);
        coordinator.getNativePlayer().ensureConnected(null);
        preferenceManager = new PreferenceManager(this);

        if (savedInstanceState != null) {
            selectedTabId = savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_home);
        }

        applyFloatingDockInsets();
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
                switchToMainTab(R.id.nav_home, null);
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

    private void applyFloatingDockInsets() {
        final ViewGroup.MarginLayoutParams lp =
                (ViewGroup.MarginLayoutParams) binding.floatingDock.getLayoutParams();
        final int baseBottomMargin = lp.bottomMargin;
        ViewCompat.setOnApplyWindowInsetsListener(binding.floatingDock, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            params.bottomMargin = baseBottomMargin + bars.bottom;
            v.setLayoutParams(params);
            return insets;
        });
    }

    private void setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener(item -> {
            if (suppressNavSelection) {
                return true;
            }
            int id = item.getItemId();
            if (id == R.id.nav_home || id == R.id.nav_search || id == R.id.nav_library || id == R.id.nav_browser) {
                switchToMainTab(id, null);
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

    public void openInAppBrowser(@NonNull String url) {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        suppressNavSelection = true;
        binding.bottomNav.setSelectedItemId(R.id.nav_browser);
        suppressNavSelection = false;
        switchToMainTab(R.id.nav_browser, url);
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
                navigateToTab(R.id.nav_browser);
            } else {
                openFullPlayer();
            }
        });
        binding.btnMiniPlayPause.setOnClickListener(v -> coordinator.togglePlayPause());
    }

    private void observePlayback() {
        coordinator.getNowPlaying().observe(this, this::updateMiniPlayer);
    }

    private void syncChromeVisibility() {
        updateMiniPlayer(coordinator.getNowPlaying().getValue());
    }

    private void updateMiniPlayer(@Nullable NowPlaying np) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment overlayOrActive = fm.findFragmentById(R.id.fragment_container);
        boolean isOverlay = overlayOrActive != null
                && overlayOrActive.isVisible()
                && ((overlayOrActive instanceof PlayerFragment)
                || (overlayOrActive instanceof OnboardingFragment)
                || (overlayOrActive instanceof SettingsFragment));

        binding.bottomNavContainer.setVisibility(isOverlay ? View.GONE : View.VISIBLE);

        Fragment browser = fm.findFragmentByTag(TAG_BROWSER);
        boolean viewingBrowser = !isOverlay && browser != null && browser.isVisible() && selectedTabId == R.id.nav_browser;
        boolean hideWebMiniOnBrowser = viewingBrowser && np != null && np.sourceType == PlaybackSource.Type.WEB;

        if (np == null || !np.isActive || isOverlay || hideWebMiniOnBrowser) {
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
        switchToMainTab(R.id.nav_home, null);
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

    private void switchToMainTab(@IdRes int tabId, @Nullable String browserUrl) {
        selectedTabId = tabId;
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        // Remove onboarding if still present
        Fragment active = fm.findFragmentById(R.id.fragment_container);
        FragmentTransaction tx = fm.beginTransaction();
        if (active instanceof OnboardingFragment) {
            tx.remove(active);
        }

        String targetTag = tagForTab(tabId);
        String[] allTags = {TAG_HOME, TAG_SEARCH, TAG_LIBRARY, TAG_BROWSER};
        for (String tag : allTags) {
            Fragment f = fm.findFragmentByTag(tag);
            if (f != null && !tag.equals(targetTag)) {
                tx.hide(f);
            }
        }

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            target = createTabFragment(tabId, browserUrl);
            tx.add(R.id.fragment_container, target, targetTag);
        } else {
            tx.show(target);
            if (target instanceof BrowserFragment && browserUrl != null && !browserUrl.isEmpty()) {
                ((BrowserFragment) target).loadInput(browserUrl);
            }
        }

        tx.commit();
        binding.fragmentContainer.post(this::syncChromeVisibility);
    }

    @NonNull
    private String tagForTab(@IdRes int tabId) {
        if (tabId == R.id.nav_search) return TAG_SEARCH;
        if (tabId == R.id.nav_library) return TAG_LIBRARY;
        if (tabId == R.id.nav_browser) return TAG_BROWSER;
        return TAG_HOME;
    }

    @NonNull
    private Fragment createTabFragment(@IdRes int tabId, @Nullable String browserUrl) {
        if (tabId == R.id.nav_search) return new SearchFragment();
        if (tabId == R.id.nav_library) return new LibraryFragment();
        if (tabId == R.id.nav_browser) return BrowserFragment.newInstance(browserUrl);
        return new HomeFragment();
    }
}
