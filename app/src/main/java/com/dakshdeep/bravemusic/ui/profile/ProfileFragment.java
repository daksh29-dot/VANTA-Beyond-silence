package com.dakshdeep.bravemusic.ui.profile;

import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentProfileBinding;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private PreferenceManager preferenceManager;
    private int favCount = 0;
    private int playlistCount = 0;
    private int localCount = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        preferenceManager = new PreferenceManager(requireContext());
        LibraryRepository repo = LibraryRepository.getInstance(requireContext());
        LocalMediaScanner scanner = LocalMediaScanner.getInstance(requireContext());

        applySystemInsets();

        binding.btnProfileOpenBrowser.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });
        binding.btnProfileStreamUrl.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showPlayStreamDialog();
            }
        });

        binding.switchProfileDynamicTheme.setChecked(preferenceManager.isDynamicThemeEnabled());
        binding.switchProfileDynamicTheme.setOnCheckedChangeListener((b, checked) ->
                preferenceManager.setDynamicThemeEnabled(checked)
        );

        binding.switchProfileBrowserHistory.setChecked(preferenceManager.isBrowserHistoryEnabled());
        binding.switchProfileBrowserHistory.setOnCheckedChangeListener((b, checked) ->
                preferenceManager.setBrowserHistoryEnabled(checked)
        );

        binding.btnProfileClearBrowser.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear Browser Data")
                        .setMessage("Clear in-app browsing history, cache, and cookies?")
                        .setPositiveButton("Clear", (d, w) -> {
                            repo.clearBrowserHistory();
                            CookieManager.getInstance().removeAllCookies(null);
                            CookieManager.getInstance().flush();
                            if (getActivity() instanceof MainActivity) {
                                ((MainActivity) getActivity()).clearBrowserSession();
                            }
                            Toast.makeText(requireContext(), "Browser data cleared.", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show()
        );

        binding.btnProfileClearAll.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear All Local Data")
                        .setMessage("Delete all listening history, browser history, and favourites?")
                        .setPositiveButton("Delete", (d, w) -> {
                            repo.clearAllLocalData();
                            Toast.makeText(requireContext(), "Local data cleared.", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show()
        );

        repo.getFavourites().observe(getViewLifecycleOwner(), list -> {
            favCount = list != null ? list.size() : 0;
            updateStats();
        });
        repo.getAllPlaylists().observe(getViewLifecycleOwner(), list -> {
            playlistCount = list != null ? list.size() : 0;
            updateStats();
        });
        scanner.getLocalAudioTracks().observe(getViewLifecycleOwner(), list -> {
            localCount = list != null ? list.size() : 0;
            updateStats();
        });

        binding.tvProfileVersion.setText(resolveVersionSummary());
    }

    private void updateStats() {
        if (binding == null) return;
        binding.tvProfileStats.setText(
                localCount + " Local Songs • " + playlistCount + " Playlists • " + favCount + " Favourites"
        );
    }

    @SuppressWarnings("deprecation")
    private String resolveVersionSummary() {
        try {
            PackageInfo info = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode()
                    : info.versionCode;
            return getString(R.string.settings_version_format, info.versionName, code);
        } catch (PackageManager.NameNotFoundException e) {
            return "StreamSync • BraveMusic 2.0";
        }
    }

    private void applySystemInsets() {
        final int baseTop = binding.profileContent.getPaddingTop();
        final int baseBottom = binding.profileContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.profileContent, (v, insets) -> {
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
