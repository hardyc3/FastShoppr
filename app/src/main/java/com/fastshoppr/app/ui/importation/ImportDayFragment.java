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
import com.fastshoppr.app.ui.common.DatePickerUtil;
import com.fastshoppr.app.ui.common.NfcPayloadHolder;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiErrorText;
import com.fastshoppr.app.ui.common.UiMessageText;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
    adapter = new ImportReviewAdapter();
    binding.importReviewRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.importReviewRecycler.setAdapter(adapter);

    binding.importPickFileButton.setOnClickListener(
        v -> pickFileLauncher.launch(new String[] {"application/json"}));
    binding.importTargetDateButton.setOnClickListener(v -> showTargetDatePicker());
    binding.importConfirmButton.setOnClickListener(v -> viewModel.confirmImport());

    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel.getEvents().observe(getViewLifecycleOwner(), this::handleEvent);

    NfcAdapter nfcAdapter = NfcAdapter.getDefaultAdapter(requireContext());
    if (nfcAdapter != null && nfcAdapter.isEnabled()) {
      binding.importHint.setText(R.string.import_nfc_hint);
    }
    consumeNfcPayload();
  }

  @Override
  public void onResume() {
    super.onResume();
    consumeNfcPayload();
  }

  private void consumeNfcPayload() {
    if (viewModel == null) {
      return;
    }
    String nfcJson = nfcPayloadHolder.take();
    if (nfcJson != null) {
      viewModel.parseJson(nfcJson);
    }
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
      binding.importTargetDateButton.setVisibility(View.GONE);
      binding.importReviewHint.setVisibility(View.GONE);
      binding.importReviewRecycler.setVisibility(View.GONE);
      binding.importConfirmButton.setVisibility(View.GONE);
      return;
    }
    binding.importError.setVisibility(View.GONE);
    ImportPlan plan = ImportDayViewModel.planOf(state);
    if (plan == null) {
      binding.importTargetDateButton.setVisibility(View.GONE);
      binding.importReviewHint.setVisibility(View.GONE);
      binding.importReviewRecycler.setVisibility(View.GONE);
      binding.importConfirmButton.setVisibility(View.GONE);
      return;
    }
    binding.importTargetDateButton.setText(
        getString(R.string.import_target_date, plan.targetDate().toString()));
    binding.importTargetDateButton.setVisibility(View.VISIBLE);
    binding.importReviewHint.setText(
        plan.incomingCount() == 0 ? R.string.import_empty : R.string.import_review_hint);
    binding.importReviewHint.setVisibility(View.VISIBLE);
    binding.importReviewRecycler.setVisibility(View.VISIBLE);
    binding.importConfirmButton.setVisibility(View.VISIBLE);
    binding.importConfirmButton.setEnabled(plan.incomingCount() > 0);
    adapter.submitGroups(plan.groups());
  }

  private void handleEvent(SingleEvent<ImportUiEvent> event) {
    ImportUiEvent content = event.getContentIfNotHandled();
    if (content == null) {
      return;
    }
    if (content instanceof ImportUiEvent.ShowError showError) {
      Snackbar.make(
              binding.getRoot(),
              getString(UiErrorText.stringRes(showError.error())),
              Snackbar.LENGTH_SHORT)
          .show();
    } else if (content instanceof ImportUiEvent.ShowMessage showMessage) {
      Snackbar.make(
              binding.getRoot(),
              getString(UiMessageText.stringRes(showMessage.message())),
              Snackbar.LENGTH_SHORT)
          .show();
    } else if (content instanceof ImportUiEvent.Imported) {
      Navigation.findNavController(requireView()).popBackStack(R.id.lists, false);
    }
  }

  private void readDocument(Uri uri) {
    if (uri == null || binding == null) {
      return;
    }
    ContentResolver resolver = requireContext().getContentResolver();
    CompletableFuture.supplyAsync(() -> readText(resolver, uri), executor)
        .whenComplete(
            (json, error) -> {
              if (!isAdded()) {
                return;
              }
              if (error != null || json == null) {
                viewModel.reportReadError();
                return;
              }
              viewModel.parseJson(json);
            });
  }

  private static String readText(ContentResolver resolver, Uri uri) {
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
      return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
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
