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
package com.fastshoppr.app.domain.port;

import java.io.File;
import java.io.IOException;

/** Owns temporary capture images without exposing the concrete data-layer store to the UI. */
public interface CaptureImageStorage {

  File newImageFile() throws IOException;

  String copyToCache(String sourceUri) throws IOException;

  void delete(String path);

  boolean exists(String path);

  void deleteAll();
}
