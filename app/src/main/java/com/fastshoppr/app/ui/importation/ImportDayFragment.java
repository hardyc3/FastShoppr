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
package com.fastshoppr.app.ui.importation;

import android.app.Activity;
import android.content.ContentResolver;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentImportDayBinding;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.ui.common.DatePickerUtil;
import com.fastshoppr.app.ui.common.DateText;
import com.fastshoppr.app.ui.common.NfcPayloadHolder;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiErrorText;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

@AndroidEntryPoint
public final class ImportDayFragment extends Fragment {

  static final long MAX_IMPORT_BYTES = 1024L * 1024L;

  private final ActivityResultLauncher<String[]> pickFileLauncher =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::readDocument);

  @Inject ExecutorService executor;
  @Inject NfcPayloadHolder nfcPayloadHolder;

  private FragmentImportDayBinding binding;
  private ImportDayViewModel viewModel;
  private ImportReviewAdapter adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentImportDayBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(ImportDayViewModel.class);
    adapter =
        new ImportReviewAdapter((storeId, checked) -> viewModel.toggleStore(storeId, checked));
    binding.importReviewRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.importReviewRecycler.setAdapter(adapter);

    binding.importPickFileButton.setOnClickListener(
        v -> pickFileLauncher.launch(importMimeTypes()));
    binding.importTargetDateButton.setOnClickListener(v -> showTargetDatePicker());
    binding.importConfirmButton.setOnClickListener(v -> viewModel.confirmImport());

    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel.getEvents().observe(getViewLifecycleOwner(), this::handleEvent);
    nfcPayloadHolder
        .getPayload()
        .observe(
            getViewLifecycleOwner(),
            event -> {
              byte[] payload = event.getContentIfNotHandled();
              if (payload == null) {
                return;
              }
              if (payload.length == 0) {
                viewModel.reportReadError();
                return;
              }
              viewModel.parsePayload(payload);
            });

    NfcAdapter nfcAdapter = NfcAdapter.getDefaultAdapter(requireContext());
    if (nfcAdapter != null && nfcAdapter.isEnabled()) {
      binding.importHint.setText(R.string.import_nfc_hint);
    }
  }

  private static String[] importMimeTypes() {
    return new String[] {
      "application/gzip", "application/x-gzip", "application/octet-stream", "application/json"
    };
  }

  private void showTargetDatePicker() {
    ImportUiState state = viewModel.getState().getValue();
    LocalDate initial =
        state != null && state.getTargetDate() != null ? state.getTargetDate() : LocalDate.now();
    DatePickerUtil.showDatePicker(this, initial, viewModel::setTargetDate);
  }

  private void render(ImportUiState state) {
    binding.importProgress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
    if (state.getError() != null) {
      binding.importError.setText(UiErrorText.stringRes(state.getError()));
      binding.importError.setVisibility(View.VISIBLE);
    } else {
      binding.importError.setVisibility(View.GONE);
    }
    ImportPlan plan = state.getPlan();
    if (plan == null) {
      binding.importTargetDateButton.setVisibility(View.GONE);
      binding.importReviewHint.setVisibility(View.GONE);
      binding.importReviewRecycler.setVisibility(View.GONE);
      binding.importConfirmButton.setVisibility(View.GONE);
      return;
    }
    String targetText = DateText.formatMedium(plan.targetDate());
    binding.importTargetDateButton.setText(getString(R.string.import_target_date, targetText));
    binding.importTargetDateButton.setContentDescription(
        getString(R.string.a11y_import_target_date, targetText));
    binding.importTargetDateButton.setVisibility(View.VISIBLE);
    boolean hasSelectedStoreData = false;
    for (ImportPlan.StoreGroup group : plan.groups()) {
      if (group.selected() && (group.signCount() > 0 || group.manualCacheCount() > 0)) {
        hasSelectedStoreData = true;
        break;
      }
    }
    String hint =
        plan.incomingCount() == 0 && !hasSelectedStoreData
            ? getString(R.string.import_empty)
            : getString(R.string.import_review_hint);
    if (plan.skippedStoreCount() > 0) {
      hint += "\n" + getString(R.string.import_skipped_stores, plan.skippedStoreCount());
    }
    binding.importReviewHint.setText(hint);
    binding.importReviewHint.setVisibility(View.VISIBLE);
    binding.importReviewRecycler.setVisibility(View.VISIBLE);
    binding.importConfirmButton.setVisibility(View.VISIBLE);
    binding.importConfirmButton.setEnabled(
        (plan.incomingCount() > 0 || hasSelectedStoreData) && !state.isLoading());
    adapter.submitGroups(plan.groups());
  }

  private void handleEvent(SingleEvent<ImportUiEvent> event) {
    ImportUiEvent content = event.getContentIfNotHandled();
    if (!(content instanceof ImportUiEvent.Imported imported)) {
      return;
    }
    ImportResult result = imported.result();
    String message;
    if (result.signsAdded() > 0
        || result.signsKeptLocal() > 0
        || result.manualCacheAdded() > 0
        || result.manualCacheKeptLocal() > 0) {
      message =
          getString(
              R.string.import_result_store_data,
              result.addedCount(),
              result.conflictCount(),
              result.signsAdded(),
              result.signsKeptLocal(),
              result.manualCacheAdded(),
              result.manualCacheKeptLocal());
      if (result.skippedStoreCount() > 0) {
        message += " " + getString(R.string.import_skipped_stores, result.skippedStoreCount());
      }
    } else if (result.skippedStoreCount() > 0) {
      message =
          getString(
              R.string.import_result_skipped,
              result.addedCount(),
              result.conflictCount(),
              result.skippedStoreCount());
    } else {
      message = getString(R.string.import_result, result.addedCount(), result.conflictCount());
    }
    Snackbar.make(
            requireActivity().findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG)
        .show();
    Navigation.findNavController(requireView()).popBackStack(R.id.lists, false);
  }

  private void readDocument(Uri uri) {
    if (uri == null || binding == null) {
      return;
    }
    ContentResolver resolver = requireContext().getContentResolver();
    CompletableFuture.supplyAsync(() -> readBytes(resolver, uri), executor)
        .whenComplete(
            (bytes, error) -> {
              Activity activity = getActivity();
              if (activity == null) {
                return;
              }
              activity.runOnUiThread(
                  () -> {
                    if (binding == null || viewModel == null || !isAdded()) {
                      return;
                    }
                    if (error != null || bytes == null) {
                      viewModel.reportReadError();
                      return;
                    }
                    viewModel.parsePayload(bytes);
                  });
            });
  }

  private static byte[] readBytes(ContentResolver resolver, Uri uri) {
    try (InputStream stream = resolver.openInputStream(uri)) {
      if (stream == null) {
        throw new IOException("Document is empty");
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      int read;
      long total = 0;
      while ((read = stream.read(buffer)) != -1) {
        total += read;
        if (total > MAX_IMPORT_BYTES) {
          throw new IOException("Import file is too large");
        }
        bytes.write(buffer, 0, read);
      }
      return bytes.toByteArray();
    } catch (IOException error) {
      throw new CompletionException(error);
    }
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
    adapter = null;
  }
}
