/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

import android.net.Uri;
import java.io.File;
import java.io.IOException;

/** Owns temporary capture images without exposing the concrete data-layer store to the UI. */
public interface CaptureImageStorage {

  File newImageFile() throws IOException;

  String copyToCache(String sourceUri) throws IOException;

  File copyToCache(Uri sourceUri) throws IOException;

  void delete(String path);

  boolean exists(String path);

  void deleteAll();
}
