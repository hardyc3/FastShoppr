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
package com.fastshoppr.app.ui.capture;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.ItemReviewLineBinding;
import com.google.android.material.button.MaterialButton;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Renders editable review lines and forwards row actions to the Fragment. */
final class ReviewAdapter
    extends ListAdapter<ReviewViewModel.ReviewLine, ReviewAdapter.ViewHolder> {

  static final DiffUtil.ItemCallback<ReviewViewModel.ReviewLine> DIFF =
      new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(
            @NonNull ReviewViewModel.ReviewLine oldItem,
            @NonNull ReviewViewModel.ReviewLine newItem) {
          return oldItem.getLineId() == newItem.getLineId();
        }

        @Override
        public boolean areContentsTheSame(
            @NonNull ReviewViewModel.ReviewLine oldItem,
            @NonNull ReviewViewModel.ReviewLine newItem) {
          return Objects.equals(oldItem.getText(), newItem.getText())
              && oldItem.isSelected() == newItem.isSelected()
              && oldItem.getConfidence() == newItem.getConfidence()
              && oldItem.isManual() == newItem.isManual()
              && Objects.equals(oldItem.getDisplayName(), newItem.getDisplayName())
              && Objects.equals(oldItem.getStoreId(), newItem.getStoreId())
              && Objects.equals(oldItem.getTargetDate(), newItem.getTargetDate());
        }
      };

  interface Listener {
    void onLineSelected(int position, boolean selected);

    void onLineTextChanged(int position, String text);

    void onStoreClicked(int position);

    void onDateClicked(int position);

    String storeLabel(@Nullable String storeId);

    String dateLabel(@Nullable String targetDate);

    boolean isLowConfidence(ReviewViewModel.ReviewLine line);
  }

  private final Listener listener;

  ReviewAdapter(Listener listener) {
    super(DIFF);
    this.listener = listener;
  }

  void submitLines(List<ReviewViewModel.ReviewLine> updatedLines) {
    submitList(List.copyOf(updatedLines));
  }

  @NonNull
  @Override
  public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    ItemReviewLineBinding binding =
        ItemReviewLineBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
    return new ViewHolder(binding);
  }

  @Override
  public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
    holder.bind(getItem(position));
  }

  final class ViewHolder extends RecyclerView.ViewHolder {

    final ItemReviewLineBinding binding;
    final CheckBox checkBox;
    final EditText textField;
    private final TextView displayNameText;
    private final TextView confidenceText;
    private final MaterialButton storeButton;
    private final MaterialButton dateButton;
    @Nullable private TextWatcher watcher;

    private ViewHolder(ItemReviewLineBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
      checkBox = binding.checkBox;
      textField = binding.textField;
      displayNameText = binding.displayNameText;
      confidenceText = binding.confidenceText;
      storeButton = binding.storeButton;
      dateButton = binding.dateButton;
      checkBox.setOnCheckedChangeListener(
          (button, checked) -> {
            int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
              listener.onLineSelected(position, checked);
            }
          });
      storeButton.setOnClickListener(
          v -> {
            int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
              listener.onStoreClicked(position);
            }
          });
      dateButton.setOnClickListener(
          v -> {
            int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
              listener.onDateClicked(position);
            }
          });
    }

    private void bind(ReviewViewModel.ReviewLine line) {
      checkBox.setOnCheckedChangeListener(null);
      checkBox.setChecked(line.isSelected());
      checkBox.setOnCheckedChangeListener(
          (button, checked) -> {
            int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
              listener.onLineSelected(position, checked);
            }
          });
      bindText(line);
      bindConfidence(line);
      bindDisplayName(line);

      String storeLabel = listener.storeLabel(line.getStoreId());
      String dateLabel = listener.dateLabel(line.getTargetDate());
      storeButton.setText(storeLabel);
      dateButton.setText(dateLabel);
      Context context = binding.getRoot().getContext();
      checkBox.setContentDescription(
          context.getString(R.string.a11y_review_select, line.getText()));
      storeButton.setContentDescription(
          context.getString(R.string.a11y_review_store, line.getText(), storeLabel));
      dateButton.setContentDescription(
          context.getString(R.string.a11y_review_date, line.getText(), dateLabel));
    }

    private void bindText(ReviewViewModel.ReviewLine line) {
      if (watcher != null) {
        textField.removeTextChangedListener(watcher);
      }
      if (!line.getText().equals(textField.getText().toString())) {
        textField.setText(line.getText());
      }
      watcher =
          new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable editable) {
              int position = getBindingAdapterPosition();
              if (position != RecyclerView.NO_POSITION) {
                listener.onLineTextChanged(position, editable.toString());
              }
            }
          };
      textField.addTextChangedListener(watcher);
    }

    private void bindDisplayName(ReviewViewModel.ReviewLine line) {
      String displayName = line.getDisplayName();
      if (displayName == null || displayName.isBlank()) {
        displayNameText.setVisibility(View.GONE);
        return;
      }
      displayNameText.setText(
          displayNameText.getContext().getString(R.string.ai_cleanup_accepted_name, displayName));
      displayNameText.setVisibility(View.VISIBLE);
    }

    private void bindConfidence(ReviewViewModel.ReviewLine line) {
      if (line.isManual()) {
        confidenceText.setVisibility(View.GONE);
        return;
      }
      confidenceText.setVisibility(View.VISIBLE);
      if (listener.isLowConfidence(line)) {
        confidenceText.setText(R.string.low_confidence);
        confidenceText.setTextColor(
            resolveColor(textField.getContext(), androidx.appcompat.R.attr.colorError));
      } else {
        confidenceText.setTextColor(
            resolveColor(
                textField.getContext(), com.google.android.material.R.attr.colorOnSurface));
        confidenceText.setText(
            String.format(Locale.getDefault(), "%.0f%%", line.getConfidence() * 100f));
      }
    }

    private int resolveColor(Context context, int attr) {
      TypedValue value = new TypedValue();
      if (context.getTheme().resolveAttribute(attr, value, true) && value.resourceId != 0) {
        return context.getColor(value.resourceId);
      }
      return value.data;
    }
  }
}
