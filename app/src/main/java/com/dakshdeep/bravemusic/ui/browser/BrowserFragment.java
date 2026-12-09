package com.dakshdeep.bravemusic.ui.browser;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.BookmarkEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentBrowserBinding;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.playback.SourceRouter;
import com.dakshdeep.bravemusic.ui.video.NativeVideoActivity;

import java.util.List;

public class BrowserFragment extends Fragment {

    private static final String ARG_INITIAL_URL = "initial_url";

    private FragmentBrowserBinding binding;
    private LibraryRepository libraryRepository;
    private PreferenceManager preferenceManager;
    private PlaybackCoordinator coordinator;

    private String currentUrl = "https://music.youtube.com/";
    private String currentTitle = "YouTube Music";
    private boolean isCurrentBookmarked = false;
    private boolean isWebMediaPlaying = false;

    @Nullable private View customView;
    @Nullable private WebChromeClient.CustomViewCallback customViewCallback;

    private final Handler mediaPollHandler = new Handler(Looper.getMainLooper());
    private final Runnable mediaPollRunnable = new Runnable() {
        @Override
        public void run() {
            pollWebMediaState();
            mediaPollHandler.postDelayed(this, 1500L);
        }
    };

    public static BrowserFragment newInstance(@Nullable String url) {
        BrowserFragment fragment = new BrowserFragment();
        if (url != null && !url.isEmpty()) {
            Bundle args = new Bundle();
            args.putString(ARG_INITIAL_URL, url);
            fragment.setArguments(args);
        }
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentBrowserBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        libraryRepository = LibraryRepository.getInstance(requireContext());
        preferenceManager = new PreferenceManager(requireContext());
        coordinator = PlaybackCoordinator.getInstance(requireContext());

        applySystemInsets();

        Bundle args = getArguments();
        if (args != null && args.containsKey(ARG_INITIAL_URL)) {
            currentUrl = args.getString(ARG_INITIAL_URL, preferenceManager.getLastWebUrl());
        } else {
            currentUrl = preferenceManager.getLastWebUrl();
        }

        configureWebView();
        setupToolbar();
        observeBookmarks();

        coordinator.setWebControlDelegate(this::toggleWebMediaPlayPause);

        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (isHidden()) {
                            setEnabled(false);
                            requireActivity().getOnBackPressedDispatcher().onBackPressed();
                            setEnabled(true);
                            return;
                        }
                        if (customView != null) {
                            exitFullscreen();
                            return;
                        }
                        if (binding != null && binding.webView.canGoBack()) {
                            binding.webView.goBack();
                            return;
                        }
                        setEnabled(false);
                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        setEnabled(true);
                    }
                }
        );

        loadInput(currentUrl);
        mediaPollHandler.post(mediaPollRunnable);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings settings = binding.webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(binding.webView, true);

        binding.webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(@NonNull WebView view, @NonNull WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase() : "";
                if ("https".equals(scheme) || "http".equals(scheme)) {
                    String urlStr = uri.toString();
                    if (SourceRouter.classifyInput(urlStr) == PlaybackSource.Type.DIRECT_STREAM) {
                        routeDirectStream(urlStr);
                        return true;
                    }
                    return false;
                }
                // Safe external handoff for app schemes (mailto:, intent:, etc.)
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (ActivityNotFoundException | SecurityException ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (binding == null) return;
                currentUrl = url != null ? url : currentUrl;
                binding.etWebUrl.setText(currentUrl);
                binding.layoutWebError.setVisibility(View.GONE);
                updateNavButtons();
                refreshBookmarkIcon();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (binding == null) return;
                if (url != null && !url.isEmpty()) {
                    currentUrl = url;
                    preferenceManager.setLastWebUrl(url);
                    binding.etWebUrl.setText(url);
                }
                String title = view.getTitle();
                if (title != null && !title.trim().isEmpty()) {
                    currentTitle = title.trim();
                }
                libraryRepository.recordBrowserVisit(currentUrl, currentTitle);
                updateNavButtons();
                refreshBookmarkIcon();
                pollWebMediaState();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (binding == null || !request.isForMainFrame()) return;
                binding.layoutWebError.setVisibility(View.VISIBLE);
                binding.tvWebErrorMessage.setText(
                        error.getDescription() != null
                                ? error.getDescription() + " (" + currentUrl + ")"
                                : "Unable to load " + currentUrl
                );
            }
        });

        binding.webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (binding == null) return;
                binding.webProgress.setProgress(newProgress);
                binding.webProgress.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty()) {
                    currentTitle = title.trim();
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (binding == null) return;
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customViewCallback = callback;
                binding.fullscreenContainer.addView(view);
                binding.fullscreenContainer.setVisibility(View.VISIBLE);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });
    }

    private void exitFullscreen() {
        if (binding == null || customView == null) return;
        binding.fullscreenContainer.removeView(customView);
        binding.fullscreenContainer.setVisibility(View.GONE);
        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
        }
        customView = null;
        customViewCallback = null;
    }

    private void setupToolbar() {
        binding.btnWebBack.setOnClickListener(v -> {
            if (binding.webView.canGoBack()) binding.webView.goBack();
        });
        binding.btnWebForward.setOnClickListener(v -> {
            if (binding.webView.canGoForward()) binding.webView.goForward();
        });
        binding.btnWebReload.setOnClickListener(v -> {
            binding.layoutWebError.setVisibility(View.GONE);
            binding.webView.reload();
        });
        binding.btnWebRetry.setOnClickListener(v -> {
            binding.layoutWebError.setVisibility(View.GONE);
            binding.webView.reload();
        });
        binding.btnWebBookmark.setOnClickListener(v -> toggleBookmark());
        binding.btnWebExternal.setOnClickListener(v -> openExternalBrowser());
        binding.btnWebOpenExternalFallback.setOnClickListener(v -> openExternalBrowser());

        binding.etWebUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                loadInput(v.getText().toString());
                v.clearFocus();
                return true;
            }
            return false;
        });
    }

    public void loadInput(@NonNull String rawInput) {
        if (binding == null) return;
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) return;

        if (SourceRouter.classifyInput(trimmed) == PlaybackSource.Type.DIRECT_STREAM) {
            routeDirectStream(trimmed);
            return;
        }

        String resolvedUrl = SourceRouter.normalizeUrlOrSearch(trimmed);
        currentUrl = resolvedUrl;
        binding.layoutWebError.setVisibility(View.GONE);
        binding.etWebUrl.setText(resolvedUrl);
        binding.webView.loadUrl(resolvedUrl);
    }

    private void routeDirectStream(@NonNull String url) {
        if (SourceRouter.isDirectVideoUrl(url)) {
            Intent intent = new Intent(requireContext(), NativeVideoActivity.class);
            intent.putExtra(NativeVideoActivity.EXTRA_URI, url);
            intent.putExtra(NativeVideoActivity.EXTRA_TITLE, "Direct Video Stream");
            startActivity(intent);
        } else {
            coordinator.playDirectStream(url, "Direct Stream");
            Toast.makeText(requireContext(), "Playing stream natively in BraveMusic", Toast.LENGTH_SHORT).show();
        }
    }

    private void observeBookmarks() {
        libraryRepository.getAllBookmarks().observe(getViewLifecycleOwner(), bookmarks -> {
            if (binding == null) return;
            renderQuickBookmarks(bookmarks);
            refreshBookmarkIcon();
        });
    }

    private void renderQuickBookmarks(@Nullable List<BookmarkEntity> bookmarks) {
        binding.layoutQuickBookmarks.removeAllViews();
        if (bookmarks == null) return;

        int padH = (int) (12 * getResources().getDisplayMetrics().density);
        int padV = (int) (6 * getResources().getDisplayMetrics().density);
        int marginEnd = (int) (8 * getResources().getDisplayMetrics().density);

        for (BookmarkEntity bm : bookmarks) {
            TextView pill = new TextView(requireContext());
            pill.setText(bm.title);
            pill.setTextSize(12f);
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            pill.setBackgroundResource(R.drawable.bg_glass_chip);
            pill.setPadding(padH, padV, padH, padV);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(marginEnd);
            pill.setLayoutParams(lp);
            pill.setOnClickListener(v -> loadInput(bm.url));
            binding.layoutQuickBookmarks.addView(pill);
        }
    }

    private void refreshBookmarkIcon() {
        if (binding == null) return;
        libraryRepository.isBookmarked(currentUrl).observe(getViewLifecycleOwner(), bookmarked -> {
            if (binding == null) return;
            isCurrentBookmarked = Boolean.TRUE.equals(bookmarked);
            binding.btnWebBookmark.setImageResource(
                    isCurrentBookmarked ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark_border
            );
        });
    }

    private void toggleBookmark() {
        if (isCurrentBookmarked) {
            libraryRepository.removeBookmarkByUrl(currentUrl);
            Toast.makeText(requireContext(), "Bookmark removed", Toast.LENGTH_SHORT).show();
        } else {
            String host = Uri.parse(currentUrl).getHost();
            libraryRepository.addBookmark(
                    currentUrl,
                    currentTitle,
                    host != null ? host : currentUrl,
                    "Saved"
            );
            Toast.makeText(requireContext(), "Bookmarked inside BraveMusic", Toast.LENGTH_SHORT).show();
        }
    }

    private void openExternalBrowser() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "No external browser available", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateNavButtons() {
        if (binding == null) return;
        binding.btnWebBack.setEnabled(binding.webView.canGoBack());
        binding.btnWebBack.setAlpha(binding.webView.canGoBack() ? 1.0f : 0.35f);
        binding.btnWebForward.setEnabled(binding.webView.canGoForward());
        binding.btnWebForward.setAlpha(binding.webView.canGoForward() ? 1.0f : 0.35f);
    }

    private void pollWebMediaState() {
        if (binding == null) return;
        binding.webView.evaluateJavascript(
                "(function(){var m=document.querySelector('video,audio');if(!m)return 'none';return m.paused?'paused':'playing';})();",
                value -> {
                    if (binding == null || value == null) return;
                    if (value.contains("playing")) {
                        isWebMediaPlaying = true;
                        coordinator.updateWebSession(currentUrl, currentTitle, true);
                    } else if (value.contains("paused")) {
                        isWebMediaPlaying = false;
                        coordinator.updateWebSession(currentUrl, currentTitle, false);
                    }
                }
        );
    }

    private void toggleWebMediaPlayPause() {
        if (binding == null) return;
        binding.webView.evaluateJavascript(
                "(function(){var m=document.querySelector('video,audio');if(!m)return;if(m.paused){m.play();}else{m.pause();}})();",
                v -> pollWebMediaState()
        );
    }

    public void clearBrowserSessionData() {
        if (binding != null) {
            binding.webView.clearHistory();
            binding.webView.clearCache(true);
        }
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
    }

    private void applySystemInsets() {
        final int baseBottom = binding.browserContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.browserContent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), bars.top, v.getPaddingRight(), baseBottom + bars.bottom);
            return insets;
        });
    }

    @Override
    public void onDestroyView() {
        mediaPollHandler.removeCallbacks(mediaPollRunnable);
        coordinator.setWebControlDelegate(null);
        coordinator.clearWebSession();
        if (binding != null) {
            binding.webView.stopLoading();
            binding.webView.destroy();
            binding = null;
        }
        super.onDestroyView();
    }
}
