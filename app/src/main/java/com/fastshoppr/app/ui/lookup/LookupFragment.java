/*
 * FastShoppr
 *
 * Copyright (c) 2026 Hardy Cherry. All rights reserved.
 *
 * This source code is made available for viewing only.
 * No permission is granted to use, copy, modify, merge, publish,
 * distribute, sublicense, sell, or create derivative works from this
 * software, in whole or in part, for any purpose.
 */
package com.fastshoppr.app.ui.lookup;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentLookupBinding;
import com.fastshoppr.app.domain.model.OrganizingCounts;
import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.model.PermissionAction;
import com.fastshoppr.app.domain.model.PlatformPermission;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.ui.common.AppSettingsOpener;
import com.fastshoppr.app.ui.common.PermissionLauncherBinder;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dagger.hilt.android.AndroidEntryPoint;
import java.util.EnumSet;
import javax.inject.Inject;

@AndroidEntryPoint
public final class LookupFragment extends Fragment {

  private static final String KEY_PROMPTED_BRANDS = "prompted_branch_brands";

  private FragmentLookupBinding binding;
  private LookupViewModel viewModel;
  private final EnumSet<StoreBrand> promptedBrands = EnumSet.noneOf(StoreBrand.class);
  private boolean autoStarted;
  private boolean branchPickerVisible;

  @Inject PermissionLauncherBinder permissionRequester;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentLookupBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    if (savedInstanceState != null) {
      String[] restored = savedInstanceState.getStringArray(KEY_PROMPTED_BRANDS);
      if (restored != null) {
        for (String name : restored) {
          try {
            promptedBrands.add(StoreBrand.valueOf(name));
          } catch (IllegalArgumentException ignored) {
            // Stale brand name; ignore it.
          }
        }
      }
    }
    permissionRequester.bind(PlatformPermission.POST_NOTIFICATIONS, this);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(LookupViewModel.class);

    binding.lookupBackButton.setOnClickListener(
        v -> Navigation.findNavController(v).popBackStack());
    binding.lookupStartButton.setOnClickListener(v -> startOrganizingWithPermission());
    binding.lookupRetryFailedButton.setOnClickListener(v -> viewModel.retryFailed());
    binding.lookupCancelButton.setOnClickListener(v -> viewModel.cancel());

    viewModel.getPermissionActions().observe(getViewLifecycleOwner(), this::handlePermissionAction);
    viewModel.getStoreContext().observe(getViewLifecycleOwner(), this::renderStoreContext);
    viewModel.getProgress().observe(getViewLifecycleOwner(), this::renderProgress);
    viewModel.getCounts().observe(getViewLifecycleOwner(), this::renderCounts);
    viewModel.getPerStoreDetails().observe(getViewLifecycleOwner(), this::renderDetails);
    viewModel
        .getMissingBranch()
        .observe(
            getViewLifecycleOwner(),
            brand -> {
              if (brand != null && !autoStarted) {
                openBranchPicker((StoreBrand) brand, false);
              }
            });
    viewModel
        .getBranchCheckDone()
        .observe(
            getViewLifecycleOwner(),
            done -> {
              if (!Boolean.TRUE.equals(done)
                  || autoStarted
                  || branchPickerVisible
                  || !Boolean.TRUE.equals(viewModel.getBranchesReady().getValue())) {
                return;
              }
              autoStarted = true;
              if (!viewModel.isRunning()) {
                startOrganizingWithPermission();
              }
            });

    viewModel.loadContext();
  }

  @Override
  public void onResume() {
    super.onResume();
    branchPickerVisible = false;
    viewModel.loadContext();
  }

  @Override
  public void onStop() {
    if (viewModel != null) {
      viewModel.onScreenStopped();
    }
    super.onStop();
  }

  private void startOrganizingWithPermission() {
    if (!Boolean.TRUE.equals(viewModel.getBranchCheckDone().getValue())) {
      viewModel.loadContext();
      return;
    }
    StoreBrand missing = (StoreBrand) viewModel.getMissingBranch().getValue();
    if (missing != null) {
      openBranchPicker(missing, true);
      return;
    }
    viewModel.checkNotificationPermission();
  }

  private void handlePermissionAction(SingleEvent<PermissionAction> event) {
    PermissionAction action = event == null ? null : event.getContentIfNotHandled();
    if (action == null) {
      return;
    }
    switch (action) {
      case NONE -> {
        // The ViewModel already started organization.
      }
      case RATIONALE ->
          new MaterialAlertDialogBuilder(requireContext())
              .setMessage(R.string.lookup_permission_rationale)
              .setNegativeButton(
                  android.R.string.cancel, (d, w) -> viewModel.permissionRationaleDeclined())
              .setPositiveButton(R.string.ok, (d, w) -> viewModel.rationaleAccepted())
              .show();
      case REQUEST -> {
        // The ViewModel consumes REQUEST by calling PermissionRequester directly.
      }
      case SETTINGS -> AppSettingsOpener.open(this);
    }
  }

  private void openBranchPicker(StoreBrand brand, boolean force) {
    if (brand == null || branchPickerVisible || (!force && promptedBrands.contains(brand))) {
      return;
    }
    promptedBrands.add(brand);
    branchPickerVisible = true;
    Navigation.findNavController(requireView())
        .navigate(R.id.lookup_to_branch_picker, NavArguments.forBranch(brand));
  }

  private void renderStoreContext(String context) {
    if (context == null || context.isBlank()) {
      binding.lookupStoreContext.setText(R.string.lookup_no_store);
    } else {
      binding.lookupStoreContext.setText(getString(R.string.lookup_store_context, context));
    }
  }

  private void renderProgress(OrganizingProgress progress) {
    boolean running = progress != null && progress.running;
    binding.lookupStartButton.setEnabled(!running);
    binding.lookupCancelButton.setEnabled(running);
    if (progress == null) {
      binding.lookupStatus.setText("");
      binding.lookupProgress.setIndeterminate(false);
      binding.lookupProgress.setProgressCompat(0, false);
      return;
    }
    String status = progress.status == null ? "" : progress.status;
    if (progress.walmartNeedsForeground) {
      status = status + "\n" + getString(R.string.lookup_walmart_queued_foreground);
    }
    binding.lookupStatus.setText(status);
    int total = progress.total <= 0 ? 0 : progress.total;
    int done = Math.max(0, Math.min(progress.done, total));
    binding.lookupProgress.setIndeterminate(total <= 0 && progress.running);
    if (total > 0) {
      binding.lookupProgress.setMax(total);
      binding.lookupProgress.setProgressCompat(done, true);
    }
  }

  private void renderCounts(OrganizingCounts counts) {
    // counts shown with per-store details
  }

  private void renderDetails(String details) {
    if (details == null || details.isBlank()) {
      OrganizingCounts c = viewModel.getCounts().getValue();
      binding.lookupLog.setText(
          c == null
              ? ""
              : getString(
                  R.string.lookup_completed_counts,
                  getString(
                      R.string.organizing_counts_summary,
                      c.found,
                      c.needsReview,
                      c.notFound,
                      c.errors,
                      c.pending)));
      return;
    }
    binding.lookupLog.setText(details);
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    String[] brands = new String[promptedBrands.size()];
    int index = 0;
    for (StoreBrand brand : promptedBrands) {
      brands[index++] = brand.name();
    }
    outState.putStringArray(KEY_PROMPTED_BRANDS, brands);
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }

  @Override
  public void onDestroy() {
    permissionRequester.unbind(PlatformPermission.POST_NOTIFICATIONS, this);
    super.onDestroy();
  }
}
