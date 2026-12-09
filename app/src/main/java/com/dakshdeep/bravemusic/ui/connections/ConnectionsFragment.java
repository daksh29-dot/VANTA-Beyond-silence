package com.dakshdeep.bravemusic.ui.connections;

import android.app.AlertDialog;
import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentConnectionsBinding;
import com.dakshdeep.bravemusic.media.MediaAccessService;
import com.dakshdeep.bravemusic.media.MediaSessionRepository;

import java.util.ArrayList;
import java.util.List;

public class ConnectionsFragment extends Fragment {

    private FragmentConnectionsBinding binding;
    private PreferenceManager preferenceManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentConnectionsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        preferenceManager = new PreferenceManager(requireContext());
        applySystemInsets();

        binding.btnConnBack.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_home);
            }
        });

        binding.btnConnBrowser.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });

        // Switches
        boolean spotifyOn = preferenceManager.isServiceConnected("spotify", true);
        binding.switchSpotify.setChecked(spotifyOn);
        updateStatusText(binding.tvStatusSpotify, spotifyOn, "Connected");
        binding.switchSpotify.setOnCheckedChangeListener((b, checked) -> {
            preferenceManager.setServiceConnected("spotify", checked);
            updateStatusText(binding.tvStatusSpotify, checked, "Connected");
            MediaSessionRepository.getInstance(requireContext()).refreshSessions();
        });

        binding.switchSyncPlaylists.setChecked(preferenceManager.isSyncPlaylistsEnabled());
        binding.switchSyncPlaylists.setOnCheckedChangeListener((b, checked) ->
                preferenceManager.setSyncPlaylistsEnabled(checked)
        );

        boolean ytmOn = preferenceManager.isServiceConnected("ytm", true);
        binding.switchYtm.setChecked(ytmOn);
        updateStatusText(binding.tvStatusYtm, ytmOn, "Connected • In-App");
        binding.switchYtm.setOnCheckedChangeListener((b, checked) -> {
            preferenceManager.setServiceConnected("ytm", checked);
            updateStatusText(binding.tvStatusYtm, checked, "Connected • In-App");
            MediaSessionRepository.getInstance(requireContext()).refreshSessions();
        });

        boolean jamendoOn = preferenceManager.isServiceConnected("jamendo", true);
        binding.switchJamendo.setChecked(jamendoOn);
        updateStatusText(binding.tvStatusJamendo, jamendoOn, "Connected");
        binding.switchJamendo.setOnCheckedChangeListener((b, checked) -> {
            preferenceManager.setServiceConnected("jamendo", checked);
            updateStatusText(binding.tvStatusJamendo, checked, "Connected");
        });

        binding.btnConnectApple.setOnClickListener(v -> {
            boolean next = !preferenceManager.isServiceConnected("apple", false);
            preferenceManager.setServiceConnected("apple", next);
            binding.btnConnectApple.setText(next ? "Connected" : "Connect account");
            if (next && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.apple.com/");
            }
        });
        binding.btnConnectApple.setText(
                preferenceManager.isServiceConnected("apple", false) ? "Connected" : "Connect account"
        );

        binding.btnConnectYoutube.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://soundcloud.com/");
            }
        });

        binding.tvStreamQuality.setText(preferenceManager.getStreamQuality());
        binding.rowStreamQuality.setOnClickListener(v -> showQualityPicker());
        binding.rowOutputDevice.setOnClickListener(v -> showOutputDevices());
        binding.rowExternalAccess.setOnClickListener(v ->
                MediaAccessService.openNotificationListenerSettings(requireContext())
        );

        refreshOutputDeviceLabel();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshOutputDeviceLabel();
        boolean granted = MediaAccessService.isNotificationAccessEnabled(requireContext());
        binding.tvExternalAccessStatus.setText(
                granted ? "Enabled — Controlling external sessions" : "Disabled — Tap to enable optional external control"
        );
    }

    private void updateStatusText(@NonNull android.widget.TextView tv, boolean on, @NonNull String activeText) {
        tv.setText(on ? activeText : "Disconnected");
        tv.setTextColor(requireContext().getColor(on ? R.color.spotify_green : R.color.text_secondary));
    }

    private void showQualityPicker() {
        String[] options = {"Ultra HD / Lossless Audio", "High (320 kbps)", "Balanced (192 kbps)", "Data Saver (96 kbps)"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Stream Quality")
                .setItems(options, (d, which) -> {
                    preferenceManager.setStreamQuality(options[which]);
                    binding.tvStreamQuality.setText(options[which]);
                })
                .show();
    }

    private void refreshOutputDeviceLabel() {
        AudioManager am = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        AudioDeviceInfo[] devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        String label = "Phone Speaker";
        for (AudioDeviceInfo d : devices) {
            int type = d.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                label = d.getProductName() + " (Bluetooth)";
                break;
            } else if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || type == AudioDeviceInfo.TYPE_USB_HEADSET) {
                label = "Wired Audio Headset";
                break;
            }
        }
        binding.tvOutputDevice.setText(label);
    }

    private void showOutputDevices() {
        AudioManager am = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        AudioDeviceInfo[] devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        List<String> names = new ArrayList<>();
        for (AudioDeviceInfo d : devices) {
            names.add(d.getProductName() + " (" + describeDeviceType(d.getType()) + ")");
        }
        if (names.isEmpty()) names.add("Phone Speaker");
        new AlertDialog.Builder(requireContext())
                .setTitle("Active Audio Output Devices")
                .setItems(names.toArray(new String[0]), (d, w) ->
                        Toast.makeText(requireContext(), "Output: " + names.get(w), Toast.LENGTH_SHORT).show()
                )
                .setPositiveButton("Close", null)
                .show();
    }

    private static String describeDeviceType(int type) {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET) return "Bluetooth";
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES) return "Wired";
        if (type == AudioDeviceInfo.TYPE_USB_HEADSET || type == AudioDeviceInfo.TYPE_USB_DEVICE) return "USB Audio";
        if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return "Speaker";
        if (type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) return "Earpiece";
        return "Audio Output";
    }

    private void applySystemInsets() {
        final int baseTop = binding.connectionsContent.getPaddingTop();
        final int baseBottom = binding.connectionsContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.connectionsContent, (v, insets) -> {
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
