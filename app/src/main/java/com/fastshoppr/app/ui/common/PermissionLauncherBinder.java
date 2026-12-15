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
package com.fastshoppr.app.ui.common;

import androidx.fragment.app.Fragment;
import com.fastshoppr.app.domain.model.PlatformPermission;

/** UI-owned lifecycle hook for the Android runtime-permission launcher. */
public interface PermissionLauncherBinder {

  void bind(PlatformPermission permission, Fragment fragment);

  void unbind(PlatformPermission permission, Fragment fragment);
}
