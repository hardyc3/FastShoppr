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
package com.fastshoppr.app.ui.lists;

import android.content.Intent;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentListsBinding;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.model.OverduePrompt;
import com.fastshoppr.app.domain.usecase.HandleOverdueListUseCase;
import com.fastshoppr.app.ui.common.DatePickerUtil;
import com.fastshoppr.app.ui.common.NfcJsonTransfer;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiErrorText;
import com.fastshoppr.app.ui.common.UiMessage;
import com.fastshoppr.app.ui.common.UiMessageText;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.File;
import java.time.LocalDate;

@AndroidEntryPoint
public final class ListsFragment extends Fragment implements ShoppingListAdapter.Listener {

  private static final String EXPORT_DIRECTORY = "exports";

  private FragmentListsBinding binding;
  private ListsViewModel viewModel;
  private ShoppingListAdapter adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentListsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(ListsViewModel.class);
    adapter = new ShoppingListAdapter(this);
    binding.listsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.listsRecycler.setAdapter(adapter);

    binding.createListButton.setOnClickListener(v -> showCreateListPicker());
    binding.listsTransferButton.setOnClickListener(this::showTransferMenu);
    binding.showArchivedButton.setOnClickListener(v -> viewModel.toggleShowArchived());
    binding.openCalendarButton.setOnClickListener(
        v -> Navigation.findNavController(v).navigate(R.id.calendar));
    binding.openSettingsButton.setOnClickListener(
        v -> Navigation.findNavController(v).navigate(R.id.settings));

    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel.getEvents().observe(getViewLifecycleOwner(), this::handleEvent);
  }

  private void render(ListsUiState state) {
    binding.showArchivedButton.setText(
        state.isShowArchived() ? R.string.hide_archived : R.string.show_archived);
    if (state.getError() != null) {
      binding.listsRecycler.setVisibility(View.GONE);
      binding.listsState.showMessage(getString(UiErrorText.stringRes(state.getError())));
      return;
    }
    if (state.isLoading()) {
      binding.listsRecycler.setVisibility(View.GONE);
      binding.listsState.showLoading();
      return;
    }
    if (state.isEmpty()) {
      binding.listsRecycler.setVisibility(View.GONE);
      binding.listsState.showAction(
          getString(R.string.lists_empty_title),
          getString(R.string.create_first_list),
          v -> showCreateListPicker());
      return;
    }
    binding.listsState.showContent();
    binding.listsRecycler.setVisibility(View.VISIBLE);
    adapter.submitList(state.getRows());
  }

  private void handleEvent(SingleEvent<ListsUiEvent> event) {
    ListsUiEvent content = event.getContentIfNotHandled();
    if (content == null) {
      return;
    }
    if (content instanceof ListsUiEvent.OpenList openList) {
      Navigation.findNavController(requireView())
          .navigate(R.id.list_detail, NavArguments.forList(openList.listId()));
    } else if (content instanceof ListsUiEvent.ShowError showError) {
      Snackbar.make(
              binding.getRoot(),
              getString(UiErrorText.stringRes(showError.error())),
              Snackbar.LENGTH_SHORT)
          .show();
    } else if (content instanceof ListsUiEvent.ShowMessage showMessage) {
      Snackbar.make(
              binding.getRoot(),
              getString(UiMessageText.stringRes(showMessage.message())),
              Snackbar.LENGTH_SHORT)
          .show();
    } else if (content instanceof ListsUiEvent.ShowOverduePrompt showPrompt) {
      showOverdueDialog(showPrompt.prompt());
    } else if (content instanceof ListsUiEvent.ExportReady exportReady) {
      shareExport(exportReady.exported());
    }
  }

  private void showTransferMenu(View anchor) {
    PopupMenu menu = new PopupMenu(requireContext(), anchor);
    menu.inflate(R.menu.menu_lists_transfer);
    menu.setOnMenuItemClickListener(
        item -> {
          if (item.getItemId() == R.id.action_export_day) {
            showExportDatePicker();
            return true;
          }
          if (item.getItemId() == R.id.action_import_day) {
            Navigation.findNavController(anchor).navigate(R.id.action_lists_to_import_day);
            return true;
          }
          return false;
        });
    menu.show();
  }

  private void showExportDatePicker() {
    DatePickerUtil.showDatePicker(
        this, viewModel.initialCreateDate(), this::showExportOptionsDialog);
  }

  private void showExportOptionsDialog(LocalDate date) {
    android.widget.LinearLayout layout = new android.widget.LinearLayout(requireContext());
    layout.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = getResources().getDimensionPixelSize(R.dimen.spacing_medium);
    layout.setPadding(pad, pad, pad, pad);

    final android.widget.CheckBox includeStoreData = new android.widget.CheckBox(requireContext());
    includeStoreData.setText(R.string.export_include_store_data);
    includeStoreData.setChecked(true);
    includeStoreData.setContentDescription(getString(R.string.a11y_export_include_store_data));
    layout.addView(includeStoreData);

    android.widget.TextView note = new android.widget.TextView(requireContext());
    note.setText(R.string.export_privacy_note);
    note.setPadding(0, pad / 2, 0, 0);
    layout.addView(note);

    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.export_options_title)
        .setView(layout)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.export_action,
            (dialog, which) ->
                viewModel.exportDay(
                    date,
                    new File(requireContext().getFilesDir(), EXPORT_DIRECTORY),
                    includeStoreData.isChecked()))
        .show();
  }

  private void shareExport(ExportedDay exported) {
    if (exported.itemCount() == 0) {
      showMessage(UiMessage.EXPORT_EMPTY);
      return;
    }
    configureNfcPush(exported);
    Uri uri =
        FileProvider.getUriForFile(
            requireContext(),
            requireContext().getPackageName() + ".fileprovider",
            new File(exported.absolutePath()));
    Intent send = new Intent(Intent.ACTION_SEND);
    send.setType(exported.mimeType());
    send.putExtra(Intent.EXTRA_STREAM, uri);
    send.putExtra(
        Intent.EXTRA_SUBJECT, getString(R.string.export_subject, exported.day().toString()));
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    Intent chooser = Intent.createChooser(send, getString(R.string.export_choose_app));
    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    startActivity(chooser);
  }

  private void configureNfcPush(ExportedDay exported) {
    NfcAdapter adapter = NfcAdapter.getDefaultAdapter(requireContext());
    if (adapter == null || !adapter.isEnabled()) {
      return;
    }
    if (!NfcJsonTransfer.fitsNdef(exported.payloadBytes())) {
      clearNfcPush();
      showMessage(UiMessage.NFC_TOO_LARGE);
      return;
    }
    boolean pushReady =
        NfcJsonTransfer.setPushMessage(
            adapter, NfcJsonTransfer.message(exported.payloadBytes()), requireActivity());
    if (!pushReady) {
      showMessage(UiMessage.NFC_UNAVAILABLE);
    }
  }

  private void showMessage(UiMessage message) {
    Snackbar.make(
            binding.getRoot(), getString(UiMessageText.stringRes(message)), Snackbar.LENGTH_SHORT)
        .show();
  }

  private void showCreateListPicker() {
    LocalDate initialDate = viewModel.initialCreateDate();
    DatePickerUtil.showDatePicker(
        this,
        initialDate,
        date -> viewModel.createList(date, getString(R.string.list_name_default)));
  }

  @Override
  public void onOpenList(String listId) {
    Navigation.findNavController(requireView())
        .navigate(R.id.list_detail, NavArguments.forList(listId));
  }

  @Override
  public void onArchiveList(String listId) {
    viewModel.archiveList(listId);
  }

  @Override
  public void onResume() {
    super.onResume();
    viewModel.checkOverdue();
  }

  private void showOverdueDialog(OverduePrompt prompt) {
    if (!isAdded() || binding == null) {
      return;
    }
    String targetInfo =
        prompt.nextList() != null
            ? prompt.nextList().getShoppingDate().toString()
            : prompt.suggestedCreateDate().toString();
    String message =
        getResources()
                .getQuantityString(
                    R.plurals.overdue_message,
                    prompt.uncheckedCount(),
                    prompt.uncheckedCount(),
                    prompt.pastList().getShoppingDate().toString())
            + "\n"
            + getString(R.string.overdue_target, targetInfo);
    MaterialAlertDialogBuilder builder =
        new MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.overdue_title)
            .setMessage(message)
            .setNeutralButton(R.string.overdue_keep, (dialog, which) -> {})
            .setNegativeButton(
                R.string.overdue_missed,
                (dialog, which) ->
                    viewModel.resolveOverdue(
                        prompt, HandleOverdueListUseCase.Action.MISSED, null, null));
    if (prompt.nextList() != null) {
      builder.setPositiveButton(
          getString(R.string.overdue_move) + " (" + prompt.nextList().getShoppingDate() + ")",
          (dialog, which) ->
              viewModel.resolveOverdue(
                  prompt,
                  HandleOverdueListUseCase.Action.MOVE_UNCHECKED,
                  prompt.nextList().getId(),
                  null));
    } else {
      builder.setPositiveButton(
          getString(R.string.overdue_create_next) + " (" + prompt.suggestedCreateDate() + ")",
          (dialog, which) ->
              viewModel.resolveOverdue(
                  prompt,
                  HandleOverdueListUseCase.Action.MOVE_UNCHECKED,
                  null,
                  prompt.suggestedCreateDate()));
    }
    builder.show();
  }

  @Override
  public void onDestroyView() {
    clearNfcPush();
    super.onDestroyView();
    binding = null;
    adapter = null;
  }

  private void clearNfcPush() {
    if (!isAdded()) {
      return;
    }
    NfcAdapter adapter = NfcAdapter.getDefaultAdapter(requireContext());
    if (adapter != null) {
      NfcJsonTransfer.setPushMessage(adapter, null, requireActivity());
    }
  }
}
