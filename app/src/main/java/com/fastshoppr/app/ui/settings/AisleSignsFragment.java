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
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentAisleSignsBinding;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class AisleSignsFragment extends Fragment {

  private FragmentAisleSignsBinding binding;
  private AisleSignsViewModel viewModel;
  private AisleSignsAdapter adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentAisleSignsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(AisleSignsViewModel.class);
    adapter =
        new AisleSignsAdapter(
            new AisleSignsAdapter.Listener() {
              @Override
              public void onEdit(AisleSign sign) {
                showEditDialog(sign);
              }

              @Override
              public void onDelete(AisleSign sign) {
                confirmDelete(sign);
              }
            });
    binding.signList.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.signList.setAdapter(adapter);
    binding.toolbar.setNavigationContentDescription(R.string.action_back);
    binding.toolbar.setNavigationOnClickListener(
        v -> Navigation.findNavController(v).popBackStack());
    binding.btnCaptureSign.setOnClickListener(
        v ->
            Navigation.findNavController(v)
                .navigate(
                    R.id.action_aisle_signs_to_capture,
                    NavArguments.forStore(viewModel.getStoreId())));
    binding.btnRetry.setOnClickListener(v -> viewModel.load());
    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel
        .getOperationEvent()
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
                          ? R.string.aisle_sign_operation_success
                          : R.string.aisle_sign_operation_failed,
                      Snackbar.LENGTH_LONG)
                  .show();
            });
    viewModel.load();
  }

  @Override
  public void onResume() {
    super.onResume();
  }

  private void render(AisleSignsViewModel.UiState state) {
    if (binding == null) {
      return;
    }
    binding.toolbar.setTitle(
        state.storeName().isBlank()
            ? getString(R.string.aisle_signs_title)
            : getString(R.string.aisle_signs_store_title, state.storeName()));
    binding.loading.setVisibility(state.loading() ? View.VISIBLE : View.GONE);
    binding.errorMessage.setVisibility(state.failed() ? View.VISIBLE : View.GONE);
    binding.btnRetry.setVisibility(state.failed() ? View.VISIBLE : View.GONE);
    binding.btnCaptureSign.setEnabled(!state.failed() && !state.loading());
    adapter.submit(state.signs());
    binding.emptyMessage.setVisibility(
        !state.loading() && !state.failed() && state.signs().isEmpty() ? View.VISIBLE : View.GONE);
  }

  private void showEditDialog(AisleSign sign) {
    LinearLayout content = new LinearLayout(requireContext());
    content.setOrientation(LinearLayout.VERTICAL);
    int padding = getResources().getDimensionPixelSize(R.dimen.screen_padding);
    content.setPadding(padding, 0, padding, 0);
    TextView raw = new TextView(requireContext());
    raw.setText(getString(R.string.aisle_sign_raw_ocr_format, sign.getRawOcrText()));
    raw.setContentDescription(getString(R.string.aisle_sign_raw_ocr_description));
    content.addView(raw);
    EditText aisle = editField(getString(R.string.aisle_sign_aisle_required), sign.getAisle());
    aisle.setContentDescription(getString(R.string.aisle_sign_aisle_description));
    EditText bay = editField(getString(R.string.aisle_sign_bay_optional), sign.getBay());
    bay.setContentDescription(getString(R.string.aisle_sign_bay_description));
    EditText categories =
        editField(
            getString(R.string.aisle_sign_categories),
            String.join(" ", sign.getNormalizedTokens()));
    categories.setContentDescription(getString(R.string.aisle_sign_categories_description));
    aisle.setId(R.id.inputAisle);
    bay.setId(R.id.inputBay);
    categories.setId(R.id.inputCategories);
    content.addView(aisle);
    content.addView(bay);
    content.addView(categories);
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.aisle_sign_edit_title)
        .setView(content)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.save,
            (dialog, which) -> {
              String value = aisle.getText().toString().trim();
              if (value.isEmpty()) {
                Snackbar.make(
                        binding.getRoot(), R.string.aisle_sign_aisle_required, Snackbar.LENGTH_LONG)
                    .show();
                return;
              }
              viewModel.update(
                  sign.getId(), value, bay.getText().toString(), categories.getText().toString());
            })
        .show();
  }

  private EditText editField(String hint, String value) {
    EditText input = new EditText(requireContext());
    input.setHint(hint);
    input.setText(value == null ? "" : value);
    input.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    return input;
  }

  private void confirmDelete(AisleSign sign) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.aisle_sign_delete_title)
        .setMessage(getString(R.string.aisle_sign_delete_message, sign.getAisle()))
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.aisle_sign_delete, (dialog, which) -> viewModel.delete(sign.getId()))
        .show();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
    adapter = null;
  }
}
