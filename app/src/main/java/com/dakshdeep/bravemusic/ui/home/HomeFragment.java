package com.dakshdeep.bravemusic.ui.home;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.data.repository.MediaCatalog;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentHomeBinding;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.SourceRouter;
import com.dakshdeep.bravemusic.ui.common.ShowcaseAdapter;
import com.dakshdeep.bravemusic.ui.library.TrackListAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private PlaybackCoordinator coordinator;
    private LocalMediaScanner mediaScanner;
    private PreferenceManager preferenceManager;

    private ShowcaseAdapter continueAdapter;
    private ShowcaseAdapter trendingAdapter;
    private ShowcaseAdapter mixesAdapter;
    private TrackListAdapter localAdapter;

    private String selectedCategory = "all";
    private String searchQuery = "";

    private final ActivityResultLauncher<String> audioPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> mediaScanner.refreshAll());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        coordinator = PlaybackCoordinator.getInstance(requireContext());
        mediaScanner = LocalMediaScanner.getInstance(requireContext());
        preferenceManager = new PreferenceManager(requireContext());

        applySystemInsets();

        binding.btnOpenSettings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_profile);
            }
        });
        binding.btnOpenBrowserQuick.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });

        binding.tvTrendingSeeAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_music);
            }
        });
        binding.tvMixesSeeAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_music);
            }
        });

        // Search input
        binding.etHomeSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                binding.btnHomeSearchClear.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.etHomeSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH && !searchQuery.isEmpty()) {
                String raw = v.getText().toString().trim();
                if (getActivity() instanceof MainActivity) {
                    if (raw.startsWith("http://") || raw.startsWith("https://")) {
                        ((MainActivity) getActivity()).openInAppBrowser(SourceRouter.normalizeUrlOrSearch(raw));
                    } else {
                        ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/search?q=" + android.net.Uri.encode(raw));
                    }
                }
                return true;
            }
            return false;
        });

        binding.btnHomeSearchClear.setOnClickListener(v -> binding.etHomeSearch.setText(""));

        binding.chipGroupHomeFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_home_music) selectedCategory = "music";
            else if (id == R.id.chip_home_videos) selectedCategory = "video";
            else if (id == R.id.chip_home_live) selectedCategory = "live";
            else selectedCategory = "all";
            applyFilters();
        });

        // Carousels
        continueAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.CONTINUE_WIDE, this::launchItem);
        binding.rvContinue.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvContinue.setAdapter(continueAdapter);

        trendingAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.SQUARE_MEDIA, this::launchItem);
        binding.rvTrending.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvTrending.setAdapter(trendingAdapter);

        mixesAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.SQUARE_MEDIA, this::launchItem);
        binding.rvMixes.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvMixes.setAdapter(mixesAdapter);

        // Local tracks
        localAdapter = new TrackListAdapter(false, null);
        localAdapter.setOnTrackClickListener((track, pos) -> {
            List<TrackEntity> full = mediaScanner.getLocalAudioTracks().getValue();
            if (full != null && !full.isEmpty()) {
                coordinator.playQueue(full, pos);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });
        binding.rvHomeLocalTracks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHomeLocalTracks.setAdapter(localAdapter);

        binding.btnScanLocalAudio.setOnClickListener(v ->
                audioPermLauncher.launch(LocalMediaScanner.getRequiredAudioPermission())
        );
        binding.tvPlayAllLocal.setOnClickListener(v -> {
            List<TrackEntity> list = localAdapter.getItems();
            if (!list.isEmpty()) {
                coordinator.playQueue(list, 0);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });

        mediaScanner.getLocalAudioTracks().observe(getViewLifecycleOwner(), tracks -> {
            boolean granted = mediaScanner.isAudioPermissionGranted();
            boolean hasTracks = tracks != null && !tracks.isEmpty();
            binding.cardLocalPermission.setVisibility(!granted || !hasTracks ? View.VISIBLE : View.GONE);
            binding.rvHomeLocalTracks.setVisibility(hasTracks ? View.VISIBLE : View.GONE);
            binding.tvPlayAllLocal.setVisibility(hasTracks ? View.VISIBLE : View.GONE);
            if (hasTracks) {
                localAdapter.submitList(tracks.size() > 5 ? tracks.subList(0, 5) : tracks);
            }
        });

        renderConnectedChips();
        applyFilters();
        mediaScanner.refreshAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderConnectedChips();
    }

    private void renderConnectedChips() {
        if (binding == null) return;
        binding.layoutConnectedServices.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (MediaCatalog.ServiceInfo svc : MediaCatalog.getServices()) {
            boolean connected = preferenceManager.isServiceConnected(svc.key, svc.defaultConnected);
            View chip = inflater.inflate(R.layout.item_connected_chip, binding.layoutConnectedServices, false);
            View dot = chip.findViewById(R.id.view_service_dot);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(connected ? svc.badgeColor : 0xFF475569);
            dot.setBackground(circle);

            TextView tv = chip.findViewById(R.id.tv_service_name);
            tv.setText(svc.name);
            chip.setAlpha(connected ? 1.0f : 0.65f);
            chip.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openInAppBrowser(svc.url);
                }
            });
            binding.layoutConnectedServices.addView(chip);
        }
    }

    private void applyFilters() {
        if (binding == null) return;
        List<MediaCatalog.ShowcaseItem> cont = filterList(MediaCatalog.getContinueItems());
        List<MediaCatalog.ShowcaseItem> trend = filterList(MediaCatalog.getTrendingItems());
        List<MediaCatalog.ShowcaseItem> mixes = filterList(MediaCatalog.getPersonalizedMixes());

        continueAdapter.submitList(cont);
        binding.sectionContinue.setVisibility(cont.isEmpty() ? View.GONE : View.VISIBLE);

        trendingAdapter.submitList(trend);
        binding.sectionTrending.setVisibility(trend.isEmpty() ? View.GONE : View.VISIBLE);

        mixesAdapter.submitList(mixes);
        binding.sectionMixes.setVisibility(mixes.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private List<MediaCatalog.ShowcaseItem> filterList(List<MediaCatalog.ShowcaseItem> source) {
        List<MediaCatalog.ShowcaseItem> out = new ArrayList<>();
        for (MediaCatalog.ShowcaseItem item : source) {
            boolean catMatch = "all".equals(selectedCategory) || selectedCategory.equals(item.category);
            boolean qMatch = searchQuery.isEmpty()
                    || item.title.toLowerCase(Locale.US).contains(searchQuery)
                    || item.subtitle.toLowerCase(Locale.US).contains(searchQuery);
            if (catMatch && qMatch) {
                out.add(item);
            }
        }
        return out;
    }

    private void launchItem(@NonNull MediaCatalog.ShowcaseItem item) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).launchShowcaseItem(item);
        }
    }

    private void applySystemInsets() {
        final int baseTop = binding.homeContent.getPaddingTop();
        final int baseBottom = binding.homeContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.homeContent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), baseBottom + bars.bottom);
            return insets;
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
