package com.dakshdeep.bravemusic.ui.search;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.BookmarkEntity;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.databinding.FragmentSearchBinding;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.playback.SourceRouter;
import com.dakshdeep.bravemusic.ui.home.PortalCardAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchFragment extends Fragment {

    private static final String STATE_QUERY = "search_query";
    private static final String STATE_FILTER_ID = "search_filter_id";

    private FragmentSearchBinding binding;
    private LibraryRepository libraryRepository;
    private LocalMediaScanner mediaScanner;
    private PlaybackCoordinator coordinator;
    private SearchResultsAdapter resultsAdapter;

    private String currentQuery = "";
    private int selectedChipId = R.id.chip_search_all;

    @Nullable private LiveData<List<TrackEntity>> favsLive;
    @Nullable private LiveData<List<TrackEntity>> historyLive;
    @Nullable private LiveData<List<BookmarkEntity>> bookmarksLive;

    private List<TrackEntity> localTracksAll = new ArrayList<>();
    private List<TrackEntity> lastFavs = new ArrayList<>();
    private List<TrackEntity> lastHistory = new ArrayList<>();
    private List<BookmarkEntity> lastBookmarks = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        libraryRepository = LibraryRepository.getInstance(requireContext());
        mediaScanner = LocalMediaScanner.getInstance(requireContext());
        coordinator = PlaybackCoordinator.getInstance(requireContext());

        applySystemInsets();

        if (savedInstanceState != null) {
            currentQuery = savedInstanceState.getString(STATE_QUERY, "");
            selectedChipId = savedInstanceState.getInt(STATE_FILTER_ID, R.id.chip_search_all);
        }

        binding.btnOpenSettings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openSettings();
            }
        });

        binding.btnBrowseYtmSearch.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });

        binding.btnBrowseStream.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showPlayStreamDialog();
            }
        });

        binding.btnSearchInWeb.setOnClickListener(v -> openQueryInWebPlayer());

        PortalCardAdapter browseAdapter = new PortalCardAdapter(bm -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser(bm.url);
            }
        });
        binding.rvBrowsePortals.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvBrowsePortals.setAdapter(browseAdapter);
        libraryRepository.getAllBookmarks().observe(getViewLifecycleOwner(), browseAdapter::submitList);

        mediaScanner.getLocalAudioTracks().observe(getViewLifecycleOwner(), tracks -> {
            localTracksAll = tracks != null ? tracks : new ArrayList<>();
            renderGroupedResults();
        });

        resultsAdapter = new SearchResultsAdapter(new SearchResultsAdapter.Listener() {
            @Override
            public void onTrackClick(@NonNull TrackEntity track) {
                if (!track.uri.isEmpty()) {
                    coordinator.playLocalTrack(track);
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openFullPlayer();
                    }
                } else if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openInAppBrowser(
                            "https://music.youtube.com/search?q=" + Uri.encode(track.title + " " + track.artist)
                    );
                }
            }

            @Override
            public void onBookmarkClick(@NonNull BookmarkEntity bookmark) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openInAppBrowser(bookmark.url);
                }
            }
        });
        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSearchResults.setAdapter(resultsAdapter);

        binding.etSearchQuery.setText(currentQuery);
        binding.btnClearSearch.setVisibility(currentQuery.isEmpty() ? View.GONE : View.VISIBLE);
        binding.chipGroupSearchFilter.check(selectedChipId);

        binding.etSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s == null ? "" : s.toString().trim();
                binding.btnClearSearch.setVisibility(currentQuery.isEmpty() ? View.GONE : View.VISIBLE);
                runSearch();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.etSearchQuery.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_GO) {
                if (!currentQuery.isEmpty() && SourceRouter.classifyInput(currentQuery) == PlaybackSource.Type.DIRECT_STREAM) {
                    coordinator.playDirectStream(currentQuery, "Direct Stream");
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openFullPlayer();
                    }
                    return true;
                }
            }
            return false;
        });

        binding.btnClearSearch.setOnClickListener(v -> binding.etSearchQuery.setText(""));
        binding.btnResetSearch.setOnClickListener(v -> {
            binding.etSearchQuery.setText("");
            binding.chipGroupSearchFilter.check(R.id.chip_search_all);
        });

        binding.chipGroupSearchFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                selectedChipId = checkedIds.get(0);
                renderGroupedResults();
            }
        });

        runSearch();
    }

    private void openQueryInWebPlayer() {
        if (getActivity() instanceof MainActivity) {
            String url = currentQuery.isEmpty()
                    ? "https://music.youtube.com/"
                    : "https://music.youtube.com/search?q=" + Uri.encode(currentQuery);
            ((MainActivity) getActivity()).openInAppBrowser(url);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_QUERY, currentQuery);
        outState.putInt(STATE_FILTER_ID, selectedChipId);
    }

    private void runSearch() {
        clearSearchObservers();

        if (currentQuery.isEmpty()) {
            lastFavs = new ArrayList<>();
            lastHistory = new ArrayList<>();
            lastBookmarks = new ArrayList<>();
            renderGroupedResults();
            return;
        }

        favsLive = libraryRepository.searchFavourites(currentQuery);
        historyLive = libraryRepository.searchHistory(currentQuery);
        bookmarksLive = libraryRepository.searchBookmarks(currentQuery);

        favsLive.observe(getViewLifecycleOwner(), list -> {
            lastFavs = list != null ? list : new ArrayList<>();
            renderGroupedResults();
        });
        historyLive.observe(getViewLifecycleOwner(), list -> {
            lastHistory = list != null ? list : new ArrayList<>();
            renderGroupedResults();
        });
        bookmarksLive.observe(getViewLifecycleOwner(), list -> {
            lastBookmarks = list != null ? list : new ArrayList<>();
            renderGroupedResults();
        });
    }

    private void clearSearchObservers() {
        if (favsLive != null) favsLive.removeObservers(getViewLifecycleOwner());
        if (historyLive != null) historyLive.removeObservers(getViewLifecycleOwner());
        if (bookmarksLive != null) bookmarksLive.removeObservers(getViewLifecycleOwner());
    }

    private void renderGroupedResults() {
        if (binding == null) return;

        if (currentQuery.isEmpty()) {
            binding.scrollSearchBrowse.setVisibility(View.VISIBLE);
            binding.rvSearchResults.setVisibility(View.GONE);
            binding.layoutSearchEmpty.setVisibility(View.GONE);
            return;
        }

        binding.scrollSearchBrowse.setVisibility(View.GONE);

        List<SearchResultsAdapter.Row> rows = new ArrayList<>();
        boolean includeAll = selectedChipId == R.id.chip_search_all;

        if (includeAll || selectedChipId == R.id.chip_search_songs) {
            List<TrackEntity> matchedLocal = filterLocalTracks(currentQuery);
            if (!matchedLocal.isEmpty()) {
                rows.add(SearchResultsAdapter.Row.header("On-Device Songs", matchedLocal.size()));
                for (TrackEntity t : matchedLocal) {
                    rows.add(SearchResultsAdapter.Row.track(t));
                }
            }
        }

        if ((includeAll || selectedChipId == R.id.chip_search_favourites) && !lastFavs.isEmpty()) {
            rows.add(SearchResultsAdapter.Row.header("Favourites", lastFavs.size()));
            for (TrackEntity t : lastFavs) {
                rows.add(SearchResultsAdapter.Row.track(t));
            }
        }

        if ((includeAll || selectedChipId == R.id.chip_search_history) && !lastHistory.isEmpty()) {
            rows.add(SearchResultsAdapter.Row.header("Listening History", lastHistory.size()));
            for (TrackEntity t : lastHistory) {
                rows.add(SearchResultsAdapter.Row.track(t));
            }
        }

        if ((includeAll || selectedChipId == R.id.chip_search_bookmarks) && !lastBookmarks.isEmpty()) {
            rows.add(SearchResultsAdapter.Row.header("Web Portals & Bookmarks", lastBookmarks.size()));
            for (BookmarkEntity b : lastBookmarks) {
                rows.add(SearchResultsAdapter.Row.bookmark(b));
            }
        }

        if (rows.isEmpty()) {
            binding.rvSearchResults.setVisibility(View.GONE);
            binding.layoutSearchEmpty.setVisibility(View.VISIBLE);
        } else {
            binding.layoutSearchEmpty.setVisibility(View.GONE);
            binding.rvSearchResults.setVisibility(View.VISIBLE);
            resultsAdapter.submitRows(rows);
        }
    }

    private List<TrackEntity> filterLocalTracks(@NonNull String query) {
        String q = query.toLowerCase(Locale.US);
        List<TrackEntity> out = new ArrayList<>();
        for (TrackEntity t : localTracksAll) {
            if (t.title.toLowerCase(Locale.US).contains(q)
                    || t.artist.toLowerCase(Locale.US).contains(q)
                    || t.album.toLowerCase(Locale.US).contains(q)) {
                out.add(t);
            }
        }
        return out;
    }

    private void applySystemInsets() {
        final int baseTop = binding.searchRoot.getPaddingTop();
        final int baseRvBottom = binding.rvSearchResults.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.searchRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), v.getPaddingBottom());
            binding.rvSearchResults.setPadding(
                    binding.rvSearchResults.getPaddingLeft(),
                    binding.rvSearchResults.getPaddingTop(),
                    binding.rvSearchResults.getPaddingRight(),
                    baseRvBottom + bars.bottom
            );
            return insets;
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        clearSearchObservers();
        binding = null;
    }
}
