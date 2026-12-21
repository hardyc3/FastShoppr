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

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.ItemImportItemBinding;
import com.fastshoppr.app.databinding.ItemImportStoreBinding;
import com.fastshoppr.app.domain.model.ImportPlan;
import java.util.ArrayList;
import java.util.List;

/** Renders the store-grouped import review with conflict labels for TalkBack. */
public final class ImportReviewAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

  private static final int TYPE_STORE = 0;
  private static final int TYPE_ITEM = 1;

  private List<Object> rows = List.of();

  public void submitGroups(List<ImportPlan.StoreGroup> groups) {
    List<Object> next = new ArrayList<>();
    for (ImportPlan.StoreGroup group : groups) {
      next.add(group);
      next.addAll(group.items());
    }
    rows = List.copyOf(next);
    notifyDataSetChanged();
  }

  @Override
  public int getItemViewType(int position) {
    return rows.get(position) instanceof ImportPlan.StoreGroup ? TYPE_STORE : TYPE_ITEM;
  }

  @Override
  public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
    LayoutInflater inflater = LayoutInflater.from(parent.getContext());
    if (viewType == TYPE_STORE) {
      return new StoreHolder(ItemImportStoreBinding.inflate(inflater, parent, false));
    }
    return new ItemHolder(ItemImportItemBinding.inflate(inflater, parent, false));
  }

  @Override
  public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
    Object row = rows.get(position);
    if (row instanceof ImportPlan.StoreGroup group) {
      bindStore((StoreHolder) holder, group);
    } else if (row instanceof ImportPlan.ItemPreview item) {
      bindItem((ItemHolder) holder, item);
    }
  }

  @Override
  public int getItemCount() {
    return rows.size();
  }

  private void bindStore(StoreHolder holder, ImportPlan.StoreGroup group) {
    String name = group.storeName() == null ? group.storeId() : group.storeName();
    holder.binding.importStoreTitle.setText(
        holder
            .itemView
            .getResources()
            .getString(R.string.import_store_header, name, group.items().size()));
  }

  private void bindItem(ItemHolder holder, ImportPlan.ItemPreview item) {
    holder.binding.importItemName.setText(
        item.displayName() == null ? item.rawText() : item.displayName());
    holder.binding.importItemMeta.setText(location(holder, item));
    int statusRes = item.conflict() ? R.string.import_conflict : R.string.import_new_item;
    String status = holder.itemView.getResources().getString(statusRes);
    holder.binding.importItemStatus.setText(status);
    holder
        .binding
        .getRoot()
        .setContentDescription(
            holder
                .itemView
                .getResources()
                .getString(
                    R.string.a11y_import_item, holder.binding.importItemName.getText(), status));
  }

  private static String location(ItemHolder holder, ImportPlan.ItemPreview item) {
    if (item.aisle() == null && item.bay() == null) {
      return "";
    }
    if (item.aisle() != null && item.bay() != null) {
      return holder.itemView.getResources().getString(R.string.aisle_bay, item.aisle(), item.bay());
    }
    if (item.aisle() != null) {
      return holder.itemView.getResources().getString(R.string.aisle_only, item.aisle());
    }
    return holder.itemView.getResources().getString(R.string.bay_only, item.bay());
  }

  private static final class StoreHolder extends RecyclerView.ViewHolder {
    private final ItemImportStoreBinding binding;

    private StoreHolder(ItemImportStoreBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }

  private static final class ItemHolder extends RecyclerView.ViewHolder {
    private final ItemImportItemBinding binding;

    private ItemHolder(ItemImportItemBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }
}
