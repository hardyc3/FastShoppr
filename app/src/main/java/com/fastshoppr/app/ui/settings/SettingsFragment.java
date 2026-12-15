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
package com.fastshoppr.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentSettingsBinding;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.ui.common.StoreBrandLabel;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@AndroidEntryPoint
public final class SettingsFragment extends Fragment {

  private FragmentSettingsBinding binding;
  private SettingsViewModel viewModel;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentSettingsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);

    binding.toolbar.setTitle(R.string.settings_title);
    binding.toolbar.setNavigationContentDescription(R.string.action_back);
    binding.toolbar.setNavigationOnClickListener(
        v -> Navigation.findNavController(v).popBackStack());

    binding.switchAiCleanup.setOnCheckedChangeListener(
        (buttonView, isChecked) -> viewModel.setAiCleanupEnabled(isChecked));
    binding.switchSignLookup.setOnCheckedChangeListener(
        (buttonView, isChecked) -> viewModel.setSignLookupEnabled(isChecked));
    binding.switchAisleSignAi.setOnCheckedChangeListener(
        (buttonView, isChecked) -> viewModel.setAisleSignAiEnabled(isChecked));
    binding.btnDownloadModel.setOnClickListener(v -> viewModel.downloadModel());
    binding.btnDeleteInkModel.setOnClickListener(v -> viewModel.deleteInkModel());
    binding.btnOpenSchedule.setOnClickListener(
        v -> Navigation.findNavController(v).navigate(R.id.action_settings_to_schedule));
    binding.btnDeleteAllData.setOnClickListener(v -> confirmDeleteAllData());

    binding.btnPickBranch.setOnClickListener(
        v ->
            Navigation.findNavController(v)
                .navigate(
                    R.id.action_settings_to_branch_picker, NavArguments.forBranch(currentBrand())));
    binding.btnForgetSavedStore.setOnClickListener(this::showForgetStoreDialog);

    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel
        .getStoreMessageEvent()
        .observe(
            getViewLifecycleOwner(),
            event -> {
              SettingsViewModel.StoreMessage message = event.getContentIfNotHandled();
              if (message == null || binding == null) {
                return;
              }
              int messageRes =
                  message == SettingsViewModel.StoreMessage.STORE_CLEAR_FAILED
                      ? R.string.settings_store_clear_failed_message
                      : R.string.settings_store_removed_message;
              Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_LONG).show();
            });
    viewModel
        .getInkModelDeleteEvent()
        .observe(
            getViewLifecycleOwner(),
            event -> {
              Boolean success = event.getContentIfNotHandled();
              if (success == null || binding == null) {
                return;
              }
              Snackbar.make(
                      binding.getRoot(),
                      success
                          ? R.string.settings_ink_model_delete_success
                          : R.string.settings_ink_model_delete_failed,
                      Snackbar.LENGTH_LONG)
                  .show();
            });
    viewModel
        .getDeleteEvent()
        .observe(
            getViewLifecycleOwner(),
            event -> {
              Boolean success = event.getContentIfNotHandled();
              if (success == null || binding == null) {
                return;
              }
              if (success) {
                Navigation.findNavController(binding.getRoot()).popBackStack();
              } else {
                Snackbar.make(
                        binding.getRoot(),
                        R.string.settings_delete_all_failed,
                        Snackbar.LENGTH_LONG)
                    .show();
              }
            });
    viewModel.load();
  }

  @Override
  public void onResume() {
    super.onResume();
    if (viewModel != null) {
      viewModel.refresh();
    }
  }

  private StoreBrand currentBrand() {
    StoreBrand[] brands = StoreBrandLabel.locatorBrands();
    int position = binding.storeBrandSpinner.getSelectedItemPosition();
    return position >= 0 && position < brands.length ? brands[position] : StoreBrand.WALMART;
  }

  private void showForgetStoreDialog(View view) {
    SettingsViewModel.SettingsUiState state = viewModel.getState().getValue();
    if (state == null || state.getSelectedStores().isEmpty()) {
      Snackbar.make(view, R.string.settings_store_no_saved, Snackbar.LENGTH_LONG).show();
      return;
    }
    Map<StoreBrand, NearbyStore> selected = state.getSelectedStores();
    List<StoreBrand> brands = new ArrayList<>();
    List<String> labels = new ArrayList<>();
    for (StoreBrand brand : StoreBrandLabel.locatorBrands()) {
      NearbyStore store = selected.get(brand);
      if (store != null) {
        brands.add(brand);
        labels.add(getString(StoreBrandLabel.labelRes(brand)) + ": " + store.getLabel());
      }
    }
    View dialogView =
        LayoutInflater.from(requireContext()).inflate(R.layout.dialog_forget_store, null);
    RadioGroup options = dialogView.findViewById(R.id.forgetStoreOptions);
    Map<Integer, StoreBrand> brandByOption = new HashMap<>();
    for (int index = 0; index < brands.size(); index++) {
      MaterialRadioButton option = new MaterialRadioButton(requireContext());
      option.setId(View.generateViewId());
      option.setText(labels.get(index));
      options.addView(option);
      brandByOption.put(option.getId(), brands.get(index));
    }
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_store_forget_title)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(
                R.string.settings_store_remove,
                (selectedDialog, which) -> {
                  StoreBrand brand = brandByOption.get(options.getCheckedRadioButtonId());
                  if (brand != null) {
                    viewModel.forgetStore(brand);
                  }
                })
            .show();
    if (!brands.isEmpty()) {
      int firstId = options.getChildAt(0).getId();
      options.check(firstId);
    }
    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
  }

  private void confirmDeleteAllData() {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.settings_delete_all_title)
        .setMessage(R.string.settings_delete_all_message)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.settings_delete_all_confirm, (dialog, which) -> viewModel.deleteAllData())
        .show();
  }

  private void render(SettingsViewModel.SettingsUiState state) {
    if (binding == null) {
      return;
    }
    if (binding.switchAiCleanup.isChecked() != state.isAiCleanupEnabled()) {
      binding.switchAiCleanup.setOnCheckedChangeListener(null);
      binding.switchAiCleanup.setChecked(state.isAiCleanupEnabled());
      binding.switchAiCleanup.setOnCheckedChangeListener(
          (buttonView, isChecked) -> viewModel.setAiCleanupEnabled(isChecked));
    }
    binding.aiStatus.setText(statusTextRes(state));
    if (state.getAiStatus() == SettingsViewModel.AiStatus.DOWNLOADING) {
      binding.aiStatus.setText(
          getString(
              R.string.settings_ai_downloading_bytes,
              state.getDownloadedBytes() / (1024L * 1024L)));
    }
    binding.btnDownloadModel.setVisibility(
        state.getAiStatus() == SettingsViewModel.AiStatus.DOWNLOADABLE ? View.VISIBLE : View.GONE);
    binding.inkModelStatus.setText(inkModelStatusTextRes(state));
    binding.btnDeleteInkModel.setEnabled(
        state.getInkModelDeleteStatus() != SettingsViewModel.InkModelDeleteStatus.DELETING);
    binding.storeSummary.setText(formatStoreSummary(state));
    renderSignStores(state);
    if (binding.switchSignLookup.isChecked() != state.isSignLookupEnabled()) {
      binding.switchSignLookup.setOnCheckedChangeListener(null);
      binding.switchSignLookup.setChecked(state.isSignLookupEnabled());
      binding.switchSignLookup.setOnCheckedChangeListener(
          (buttonView, isChecked) -> viewModel.setSignLookupEnabled(isChecked));
    }
    if (binding.switchAisleSignAi.isChecked() != state.isAisleSignAiEnabled()) {
      binding.switchAisleSignAi.setOnCheckedChangeListener(null);
      binding.switchAisleSignAi.setChecked(state.isAisleSignAiEnabled());
      binding.switchAisleSignAi.setOnCheckedChangeListener(
          (buttonView, isChecked) -> viewModel.setAisleSignAiEnabled(isChecked));
    }
    binding.switchAisleSignAi.setEnabled(state.isSignLookupEnabled());
  }

  private void renderSignStores(SettingsViewModel.SettingsUiState state) {
    binding.aisleSignStores.removeAllViews();
    List<Store> stores = state.getStores();
    List<Store> deletedStores = state.getDeletedStores();
    if ((stores == null || stores.isEmpty())
        && (deletedStores == null || deletedStores.isEmpty())) {
      binding.aisleSignStores.setContentDescription(getString(R.string.aisle_sign_no_stores));
      return;
    }
    if (stores != null && !stores.isEmpty()) {
      for (Store store : stores) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_small);
        row.setPadding(pad, pad, pad, pad);

        MaterialButton button = new MaterialButton(requireContext());
        button.setText(getString(R.string.aisle_sign_store_action, store.getName()));
        button.setContentDescription(
            getString(R.string.aisle_sign_store_action_accessibility, store.getName()));
        button.setOnClickListener(
            view ->
                Navigation.findNavController(view)
                    .navigate(
                        R.id.action_settings_to_aisle_signs, NavArguments.forStore(store.getId())));
        LinearLayout.LayoutParams btnParams =
            new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMarginEnd(pad);
        button.setLayoutParams(btnParams);

        MaterialButton deleteBtn = new MaterialButton(requireContext());
        deleteBtn.setText(R.string.aisle_sign_store_delete);
        deleteBtn.setContentDescription(
            getString(R.string.aisle_sign_store_delete_accessibility, store.getName()));
        deleteBtn.setOnClickListener(view -> showDeleteStoreDialog(store));
        LinearLayout.LayoutParams delParams =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        deleteBtn.setLayoutParams(delParams);

        row.addView(button);
        row.addView(deleteBtn);
        binding.aisleSignStores.addView(row);
      }
    }
    if (deletedStores != null && !deletedStores.isEmpty()) {
      TextView section = new TextView(requireContext());
      section.setText(R.string.aisle_sign_deleted_stores);
      section.setTextAppearance(
          requireContext(),
          com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
      section.setPadding(0, getResources().getDimensionPixelSize(R.dimen.spacing_small), 0, 0);
      binding.aisleSignStores.addView(section);

      for (Store store : deletedStores) {
        MaterialButton restoreBtn = new MaterialButton(requireContext());
        restoreBtn.setText(getString(R.string.aisle_sign_store_restore, store.getName()));
        restoreBtn.setContentDescription(
            getString(R.string.aisle_sign_store_restore_accessibility, store.getName()));
        restoreBtn.setOnClickListener(view -> showRestoreStoreDialog(store));
        binding.aisleSignStores.addView(restoreBtn);
      }
    }
  }

  private void showDeleteStoreDialog(Store store) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.aisle_sign_store_delete_title)
        .setMessage(getString(R.string.aisle_sign_store_delete_message, store.getName()))
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.aisle_sign_delete_confirm,
            (dialog, which) -> viewModel.softDeleteStore(store.getId()))
        .show();
  }

  private void showRestoreStoreDialog(Store store) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.aisle_sign_store_restore_title)
        .setMessage(getString(R.string.aisle_sign_store_restore_message, store.getName()))
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.aisle_sign_restore_confirm,
            (dialog, which) -> viewModel.restoreDeletedStore(store.getId()))
        .show();
  }

  private String formatStoreSummary(SettingsViewModel.SettingsUiState state) {
    if (state.getSelectedStores().isEmpty()) {
      return getString(R.string.settings_store_no_saved);
    }
    List<String> lines = new ArrayList<>();
    for (StoreBrand brand : StoreBrandLabel.locatorBrands()) {
      NearbyStore store = state.getSelectedStores().get(brand);
      if (store != null) {
        lines.add(
            getString(
                R.string.settings_store_saved_format,
                getString(StoreBrandLabel.labelRes(brand)),
                store.getLabel()));
      }
    }
    return String.join("\n", lines);
  }

  private int inkModelStatusTextRes(SettingsViewModel.SettingsUiState state) {
    return switch (state.getInkModelDeleteStatus()) {
      case IDLE -> R.string.settings_ink_model_idle;
      case DELETING -> R.string.settings_ink_model_deleting;
      case DELETED -> R.string.settings_ink_model_deleted;
      case FAILED -> R.string.settings_ink_model_failed;
    };
  }

  private int statusTextRes(SettingsViewModel.SettingsUiState state) {
    return switch (state.getAiStatus()) {
      case CHECKING -> R.string.settings_ai_checking;
      case AVAILABLE -> R.string.settings_ai_available;
      case DOWNLOADABLE -> R.string.settings_ai_downloadable;
      case DOWNLOADING -> R.string.settings_ai_downloading;
      case QUOTA_EXCEEDED -> R.string.settings_ai_quota;
      case DOWNLOAD_FAILED -> R.string.settings_ai_download_failed;
      case UNAVAILABLE -> R.string.settings_ai_unavailable;
    };
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }
}
