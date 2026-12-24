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
import android.view.View;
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

  public interface StoreToggleListener {
    void onStoreToggled(String storeId, boolean checked);
  }

  private static final int TYPE_STORE = 0;
  private static final int TYPE_ITEM = 1;

  private final StoreToggleListener toggleListener;
  private List<Object> rows = List.of();

  public ImportReviewAdapter() {
    this(null);
  }

  public ImportReviewAdapter(StoreToggleListener toggleListener) {
    this.toggleListener = toggleListener;
  }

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
    String name = group.storeName() == null ? group.storeKey() : group.storeName();
    int count = group.items().size();
    String title =
        holder
            .itemView
            .getResources()
            .getQuantityString(R.plurals.import_store_header, count, name, count);
    holder.binding.importStoreCheckbox.setOnCheckedChangeListener(null);
    holder.binding.importStoreCheckbox.setText(title);
    holder.binding.importStoreCheckbox.setChecked(group.selected());
    holder.binding.importStoreCheckbox.setEnabled(group.available());
    holder.binding.importStoreCheckbox.setOnCheckedChangeListener(
        (buttonView, isChecked) -> {
          if (toggleListener != null) {
            toggleListener.onStoreToggled(group.storeKey(), isChecked);
          }
        });

    int statusRes;
    if (!group.available()) {
      statusRes = R.string.import_store_status_unavailable;
    } else if (group.newStore()) {
      statusRes = R.string.import_store_status_new;
    } else {
      statusRes = R.string.import_store_status_matched;
    }
    String status = holder.itemView.getResources().getString(statusRes);
    holder.binding.importStoreStatus.setText(status);
    String counts =
        holder
            .itemView
            .getResources()
            .getString(R.string.import_store_counts, group.signCount(), group.manualCacheCount());
    holder.binding.importStoreCounts.setText(counts);
    holder.binding.importStoreCounts.setVisibility(
        group.signCount() > 0 || group.manualCacheCount() > 0 ? View.VISIBLE : View.GONE);
    holder.binding.importStoreCheckbox.setContentDescription(
        holder
            .itemView
            .getResources()
            .getString(R.string.a11y_import_store_toggle, name, status, counts));
  }

  private void bindItem(ItemHolder holder, ImportPlan.ItemPreview item) {
    String name = item.rawText() == null ? item.displayName() : item.rawText();
    holder.binding.importItemName.setText(name);
    String meta = meta(holder, item);
    holder.binding.importItemMeta.setText(meta);
    holder.binding.importItemMeta.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
    int statusRes;
    if (item.excluded()) {
      statusRes = R.string.import_excluded;
    } else if (item.conflict()) {
      statusRes = R.string.import_conflict;
    } else {
      statusRes = R.string.import_new_item;
    }
    String status = holder.itemView.getResources().getString(statusRes);
    holder.binding.importItemStatus.setText(status);
    String description = meta.isEmpty() ? name + ", " + status : name + ", " + meta + ", " + status;
    holder.binding.getRoot().setContentDescription(description);
  }

  private static String meta(ItemHolder holder, ImportPlan.ItemPreview item) {
    String displayName =
        item.displayName() == null || item.displayName().equals(item.rawText())
            ? ""
            : item.displayName();
    String location = location(holder, item);
    if (displayName.isEmpty()) {
      return location;
    }
    if (location.isEmpty()) {
      return displayName;
    }
    return holder
        .itemView
        .getResources()
        .getString(R.string.import_item_meta, displayName, location);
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
