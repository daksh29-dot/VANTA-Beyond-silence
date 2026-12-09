package com.dakshdeep.bravemusic.ui.video;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.data.repository.MediaCatalog;
import com.dakshdeep.bravemusic.databinding.FragmentVideoBinding;
import com.dakshdeep.bravemusic.ui.common.ShowcaseAdapter;
import com.dakshdeep.bravemusic.ui.library.VideoListAdapter;

import java.util.List;

public class VideoFragment extends Fragment {

    private FragmentVideoBinding binding;
    private LocalMediaScanner mediaScanner;
    private int currentBannerPos = 0;

    private final ActivityResultLauncher<String> videoPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> mediaScanner.refreshAll());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentVideoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mediaScanner = LocalMediaScanner.getInstance(requireContext());
        applySystemInsets();

        binding.btnOpenProfile.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_profile);
            }
        });
        binding.btnVideoStreamUrl.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showPlayStreamDialog();
            }
        });
        binding.tvMoviesSeeAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://m.youtube.com/");
            }
        });

        // Hero Banner Carousel
        List<MediaCatalog.ShowcaseItem> heroItems = MediaCatalog.getFeaturedVideos();
        ShowcaseAdapter heroAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.FEATURED_BANNER, this::launchItem);
        LinearLayoutManager heroLm = new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false);
        binding.rvFeaturedBanner.setLayoutManager(heroLm);
        binding.rvFeaturedBanner.setAdapter(heroAdapter);
        heroAdapter.submitList(heroItems);
        new PagerSnapHelper().attachToRecyclerView(binding.rvFeaturedBanner);
        renderDots(heroItems.size(), 0);

        binding.rvFeaturedBanner.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                int pos = heroLm.findFirstCompletelyVisibleItemPosition();
                if (pos != RecyclerView.NO_POSITION && pos != currentBannerPos) {
                    currentBannerPos = pos;
                    renderDots(heroItems.size(), pos);
                }
            }
        });

        // Top Movies / Posters
        ShowcaseAdapter posterAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.VIDEO_POSTER, this::launchItem);
        binding.rvTopVideos.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvTopVideos.setAdapter(posterAdapter);
        posterAdapter.submitList(heroItems);

        // Continue Watching
        ShowcaseAdapter contAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.CONTINUE_WIDE, this::launchItem);
        binding.rvVideoContinue.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvVideoContinue.setAdapter(contAdapter);
        contAdapter.submitList(MediaCatalog.getContinueItems());

        // Live Streams
        ShowcaseAdapter liveAdapter = new ShowcaseAdapter(ShowcaseAdapter.Style.CONTINUE_WIDE, this::launchItem);
        binding.rvVideoLive.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvVideoLive.setAdapter(liveAdapter);
        liveAdapter.submitList(MediaCatalog.getLiveStreams());

        // Device Videos
        VideoListAdapter deviceVideoAdapter = new VideoListAdapter(video -> {
            Intent intent = new Intent(requireContext(), NativeVideoActivity.class);
            intent.putExtra(NativeVideoActivity.EXTRA_URI, video.uri);
            intent.putExtra(NativeVideoActivity.EXTRA_TITLE, video.title);
            startActivity(intent);
        });
        binding.rvDeviceVideos.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvDeviceVideos.setAdapter(deviceVideoAdapter);
        binding.tvScanVideos.setOnClickListener(v ->
                videoPermLauncher.launch(LocalMediaScanner.getRequiredVideoPermission())
        );

        mediaScanner.getLocalVideos().observe(getViewLifecycleOwner(), deviceVideoAdapter::submitList);
        mediaScanner.refreshAll();
    }

    private void renderDots(int count, int activeIndex) {
        if (binding == null) return;
        binding.layoutBannerDots.removeAllViews();
        int size = (int) (6 * getResources().getDisplayMetrics().density);
        int margin = (int) (4 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < count; i++) {
            View dot = new View(requireContext());
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(i == activeIndex ? 0xFFFFFFFF : 0x5594A3B8);
            dot.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(lp);
            binding.layoutBannerDots.addView(dot);
        }
    }

    private void launchItem(@NonNull MediaCatalog.ShowcaseItem item) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).launchShowcaseItem(item);
        }
    }

    private void applySystemInsets() {
        final int baseTop = binding.videoContent.getPaddingTop();
        final int baseBottom = binding.videoContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.videoContent, (v, insets) -> {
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
