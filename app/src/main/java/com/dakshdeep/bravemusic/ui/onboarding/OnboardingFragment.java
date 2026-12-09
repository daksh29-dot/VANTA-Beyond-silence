package com.dakshdeep.bravemusic.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.databinding.FragmentOnboardingBinding;

public class OnboardingFragment extends Fragment {

    private FragmentOnboardingBinding binding;

    private final ActivityResultLauncher<String> audioPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (isAdded()) {
                    LocalMediaScanner.getInstance(requireContext()).refreshAll();
                    updateStatusBadge();
                    if (granted && getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).completeOnboarding();
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentOnboardingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        final int baseTop = view.getPaddingTop();
        final int baseBottom = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), baseBottom + bars.bottom);
            return insets;
        });

        binding.btnGrantAccess.setOnClickListener(v ->
                audioPermLauncher.launch(LocalMediaScanner.getRequiredAudioPermission())
        );

        binding.btnContinue.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).completeOnboarding();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        updateStatusBadge();
    }

    private void updateStatusBadge() {
        if (binding == null) return;
        boolean granted = LocalMediaScanner.getInstance(requireContext()).isAudioPermissionGranted();
        binding.tvPermissionBadge.setText(
                granted ? "Device Music Access: Enabled" : "Device Music Access: Optional"
        );
        binding.btnGrantAccess.setVisibility(granted ? View.GONE : View.VISIBLE);
        binding.btnContinue.setText(granted ? "Continue to BraveMusic" : "Start Using BraveMusic");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
