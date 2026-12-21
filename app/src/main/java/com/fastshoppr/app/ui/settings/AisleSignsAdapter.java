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

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.ItemAisleSignBinding;
import com.fastshoppr.app.domain.model.AisleSign;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class AisleSignsAdapter extends RecyclerView.Adapter<AisleSignsAdapter.Holder> {

  public interface Listener {
    void onEdit(AisleSign sign);

    void onDelete(AisleSign sign);
  }

  private final Listener listener;
  private final List<AisleSign> signs = new ArrayList<>();

  public AisleSignsAdapter(Listener listener) {
    this.listener = listener;
  }

  public void submit(List<AisleSign> values) {
    List<AisleSign> previous = new ArrayList<>(signs);
    List<AisleSign> next = new ArrayList<>(values);
    DiffUtil.DiffResult diff =
        DiffUtil.calculateDiff(
            new DiffUtil.Callback() {
              @Override
              public int getOldListSize() {
                return previous.size();
              }

              @Override
              public int getNewListSize() {
                return next.size();
              }

              @Override
              public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return previous
                    .get(oldItemPosition)
                    .getId()
                    .equals(next.get(newItemPosition).getId());
              }

              @Override
              public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                AisleSign oldSign = previous.get(oldItemPosition);
                AisleSign newSign = next.get(newItemPosition);
                return oldSign.getStoreId().equals(newSign.getStoreId())
                    && oldSign.getRawOcrText().equals(newSign.getRawOcrText())
                    && oldSign.getNormalizedTokens().equals(newSign.getNormalizedTokens())
                    && oldSign.getAisle().equals(newSign.getAisle())
                    && Objects.equals(oldSign.getBay(), newSign.getBay())
                    && Float.compare(oldSign.getConfidence(), newSign.getConfidence()) == 0
                    && Objects.equals(oldSign.getDeletedAt(), newSign.getDeletedAt());
              }
            });
    signs.clear();
    signs.addAll(next);
    diff.dispatchUpdatesTo(this);
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    return new Holder(
        ItemAisleSignBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    holder.bind(signs.get(position));
  }

  @Override
  public int getItemCount() {
    return signs.size();
  }

  final class Holder extends RecyclerView.ViewHolder {
    private final ItemAisleSignBinding binding;

    Holder(ItemAisleSignBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }

    void bind(AisleSign sign) {
      binding.aisleText.setText(
          sign.getBay() == null
              ? binding
                  .getRoot()
                  .getContext()
                  .getString(R.string.aisle_sign_aisle_format, sign.getAisle())
              : binding
                  .getRoot()
                  .getContext()
                  .getString(R.string.aisle_sign_location_format, sign.getAisle(), sign.getBay()));
      binding.categoriesText.setText(String.join(" ", sign.getNormalizedTokens()));
      binding.rawOcrText.setText(
          binding
              .getRoot()
              .getContext()
              .getString(R.string.aisle_sign_raw_ocr_format, sign.getRawOcrText()));
      binding.btnEditSign.setContentDescription(
          binding
              .getRoot()
              .getContext()
              .getString(R.string.aisle_sign_edit_accessibility, sign.getAisle()));
      binding.btnDeleteSign.setContentDescription(
          binding
              .getRoot()
              .getContext()
              .getString(R.string.aisle_sign_delete_accessibility, sign.getAisle()));
      binding.btnEditSign.setOnClickListener(view -> listener.onEdit(sign));
      binding.btnDeleteSign.setOnClickListener(view -> listener.onDelete(sign));
    }
  }
}
