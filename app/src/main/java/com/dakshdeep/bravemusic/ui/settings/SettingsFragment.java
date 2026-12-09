package com.dakshdeep.bravemusic.ui.settings;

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
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentSettingsBinding;
import com.dakshdeep.bravemusic.media.MediaAccessService;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private PreferenceManager preferenceManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        preferenceManager = new PreferenceManager(requireContext());
        PlaybackCoordinator coordinator = PlaybackCoordinator.getInstance(requireContext());

        applySystemInsets();

        binding.btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());

        binding.switchDynamicTheme.setChecked(preferenceManager.isDynamicThemeEnabled());
        binding.switchDynamicTheme.setOnCheckedChangeListener((btn, isChecked) ->
                preferenceManager.setDynamicThemeEnabled(isChecked)
        );

        binding.switchBrowserHistory.setChecked(preferenceManager.isBrowserHistoryEnabled());
        binding.switchBrowserHistory.setOnCheckedChangeListener((btn, isChecked) ->
                preferenceManager.setBrowserHistoryEnabled(isChecked)
        );

        binding.btnClearBrowserData.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear Browser Data")
                        .setMessage("Clear in-app browsing history, cache, and website cookies?")
                        .setPositiveButton("Clear", (d, w) -> {
                            LibraryRepository.getInstance(requireContext()).clearBrowserHistory();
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

        binding.btnOpenListenerSettings.setOnClickListener(v ->
                MediaAccessService.openNotificationListenerSettings(requireContext())
        );

        binding.btnClearAllData.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear All Local Data")
                        .setMessage("Delete all listening history, browser history, and saved favourites?")
                        .setPositiveButton("Delete All", (d, w) -> {
                            LibraryRepository.getInstance(requireContext()).clearAllLocalData();
                            Toast.makeText(requireContext(), "Local data cleared.", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show()
        );

        coordinator.getNowPlaying().observe(getViewLifecycleOwner(), np -> {
            if (np != null && np.isActive) {
                binding.tvSelectedSource.setText("Active: " + np.sourceLabel + " — " + np.title);
            } else {
                binding.tvSelectedSource.setText("In-App Native Media3 & Web Player Ready");
            }
        });

        binding.tvAppVersion.setText(resolveVersionSummary());
    }

    @Override
    public void onResume() {
        super.onResume();
        boolean enabled = MediaAccessService.isNotificationAccessEnabled(requireContext());
        binding.tvAccessStatus.setText(enabled ? "Enabled (External sessions detectable)" : "Disabled (Optional for external apps)");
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
            return "BraveMusic 2.0";
        }
    }

    private void applySystemInsets() {
        final int baseTop = binding.settingsContent.getPaddingTop();
        final int baseBottom = binding.settingsContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.settingsContent, (v, insets) -> {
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
