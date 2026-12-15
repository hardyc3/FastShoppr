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

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.fastshoppr.app.databinding.ItemAisleSignReviewBinding;
import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.text.TextNormalizer;
import com.fastshoppr.app.domain.usecase.SaveAisleSignsUseCase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Editable OCR review rows; the original OCR text remains read-only. */
public final class AisleSignReviewAdapter
    extends RecyclerView.Adapter<AisleSignReviewAdapter.Holder> {

  private final List<EditableRow> rows = new ArrayList<>();
  private final Runnable onChanged;

  public AisleSignReviewAdapter(Runnable onChanged) {
    this.onChanged = onChanged;
  }

  public void submit(List<AisleSignCandidate> candidates) {
    List<EditableRow> nextRows = new ArrayList<>();
    for (AisleSignCandidate candidate : candidates) {
      nextRows.add(new EditableRow(candidate));
    }
    DiffUtil.DiffResult diff =
        DiffUtil.calculateDiff(
            new DiffUtil.Callback() {
              @Override
              public int getOldListSize() {
                return rows.size();
              }

              @Override
              public int getNewListSize() {
                return nextRows.size();
              }

              @Override
              public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return oldItemPosition == newItemPosition;
              }

              @Override
              public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return rows.get(oldItemPosition).sameAs(nextRows.get(newItemPosition));
              }
            });
    rows.clear();
    rows.addAll(nextRows);
    diff.dispatchUpdatesTo(this);
    onChanged.run();
  }

  public boolean canSave() {
    return !rows.isEmpty()
        && rows.stream().allMatch(row -> row.aisle != null && !row.aisle.isBlank());
  }

  public List<SaveAisleSignsUseCase.AisleSignCandidateDraft> drafts() {
    List<SaveAisleSignsUseCase.AisleSignCandidateDraft> result = new ArrayList<>();
    for (EditableRow row : rows) {
      String normalized = TextNormalizer.normalizeForLookup(row.categories);
      List<String> tokens =
          normalized.isBlank() ? List.of() : Arrays.asList(normalized.split("\\s+"));
      result.add(
          new SaveAisleSignsUseCase.AisleSignCandidateDraft(
              row.rawOcrText, tokens, row.aisle, row.bay, row.confidence));
    }
    return result;
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    return new Holder(
        ItemAisleSignReviewBinding.inflate(
            LayoutInflater.from(parent.getContext()), parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    holder.bind(rows.get(position), position);
  }

  @Override
  public int getItemCount() {
    return rows.size();
  }

  public final class Holder extends RecyclerView.ViewHolder {
    private final ItemAisleSignReviewBinding binding;
    private TextWatcher aisleWatcher;
    private TextWatcher bayWatcher;
    private TextWatcher categoriesWatcher;

    Holder(ItemAisleSignReviewBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }

    void bind(EditableRow row, int position) {
      removeWatchers();
      binding.rawOcrText.setText(
          binding
              .getRoot()
              .getContext()
              .getString(com.fastshoppr.app.R.string.aisle_sign_raw_ocr_format, row.rawOcrText));
      binding.inputAisle.setText(row.aisle == null ? "" : row.aisle);
      binding.inputBay.setText(row.bay == null ? "" : row.bay);
      binding.inputCategories.setText(row.categories == null ? "" : row.categories);
      binding.btnRemoveSign.setContentDescription(
          binding
              .getRoot()
              .getContext()
              .getString(
                  com.fastshoppr.app.R.string.aisle_sign_remove_row_accessibility, position + 1));
      aisleWatcher = watcher(value -> row.aisle = TextNormalizer.trimToNull(value));
      bayWatcher = watcher(value -> row.bay = TextNormalizer.trimToNull(value));
      categoriesWatcher = watcher(value -> row.categories = value);
      binding.inputAisle.addTextChangedListener(aisleWatcher);
      binding.inputBay.addTextChangedListener(bayWatcher);
      binding.inputCategories.addTextChangedListener(categoriesWatcher);
      binding.btnRemoveSign.setOnClickListener(
          view -> {
            int current = getBindingAdapterPosition();
            if (current != RecyclerView.NO_POSITION) {
              rows.remove(current);
              notifyItemRemoved(current);
              notifyItemRangeChanged(current, rows.size() - current);
              onChanged.run();
            }
          });
    }

    private TextWatcher watcher(java.util.function.Consumer<String> consumer) {
      return new TextWatcher() {
        @Override
        public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence value, int start, int before, int count) {
          consumer.accept(value == null ? "" : value.toString());
          onChanged.run();
        }

        @Override
        public void afterTextChanged(Editable value) {}
      };
    }

    private void removeWatchers() {
      if (aisleWatcher != null) {
        binding.inputAisle.removeTextChangedListener(aisleWatcher);
      }
      if (bayWatcher != null) {
        binding.inputBay.removeTextChangedListener(bayWatcher);
      }
      if (categoriesWatcher != null) {
        binding.inputCategories.removeTextChangedListener(categoriesWatcher);
      }
    }
  }

  private static final class EditableRow {
    private final String rawOcrText;
    private String categories;
    private String aisle;
    private String bay;
    private final float confidence;

    private EditableRow(AisleSignCandidate candidate) {
      rawOcrText = candidate.getRawOcrText();
      categories = candidate.getCategoryText();
      aisle = candidate.getAisle();
      bay = candidate.getBay();
      confidence = candidate.getConfidence();
    }

    private boolean sameAs(EditableRow other) {
      return rawOcrText.equals(other.rawOcrText)
          && java.util.Objects.equals(categories, other.categories)
          && java.util.Objects.equals(aisle, other.aisle)
          && java.util.Objects.equals(bay, other.bay)
          && Float.compare(confidence, other.confidence) == 0;
    }
  }
}
