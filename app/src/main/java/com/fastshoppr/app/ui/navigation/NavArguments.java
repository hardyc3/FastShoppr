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
package com.fastshoppr.app.ui.navigation;

import android.os.Bundle;
import com.fastshoppr.app.domain.model.StoreBrand;

public final class NavArguments {

  public static final String LIST_ID = "listId";
  public static final String CAPTURE_ID = "captureId";
  public static final String ITEM_ID = "itemId";
  public static final String LAUNCH_GALLERY = "launchGallery";
  public static final String BRAND = "brand";
  public static final String STORE_ID = "storeId";

  public static final String PLACEHOLDER_LIST_ID = "placeholder-list";
  public static final String PLACEHOLDER_CAPTURE_ID = "placeholder-capture";

  private NavArguments() {}

  public static Bundle forList(String listId) {
    Bundle bundle = new Bundle();
    bundle.putString(LIST_ID, listId);
    return bundle;
  }

  public static Bundle forListLaunchGallery(String listId) {
    Bundle bundle = forList(listId);
    bundle.putBoolean(LAUNCH_GALLERY, true);
    return bundle;
  }

  public static Bundle forCapture(String captureId) {
    Bundle bundle = new Bundle();
    bundle.putString(CAPTURE_ID, captureId);
    return bundle;
  }

  public static Bundle forCaptureInList(String listId, String captureId) {
    Bundle bundle = forList(listId);
    bundle.putString(CAPTURE_ID, captureId);
    return bundle;
  }

  public static Bundle forItem(String itemId) {
    Bundle bundle = new Bundle();
    bundle.putString(ITEM_ID, itemId);
    return bundle;
  }

  public static Bundle forBranch(StoreBrand brand) {
    Bundle bundle = new Bundle();
    bundle.putString(BRAND, brand.name());
    return bundle;
  }

  public static Bundle forStore(String storeId) {
    Bundle bundle = new Bundle();
    bundle.putString(STORE_ID, storeId);
    return bundle;
  }
}
