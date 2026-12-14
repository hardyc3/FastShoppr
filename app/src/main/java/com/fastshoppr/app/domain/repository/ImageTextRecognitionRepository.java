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
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.model.RecognizedLine;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** On-device text recognition for camera and gallery images. */
public interface ImageTextRecognitionRepository {

  /**
   * Runs text recognition on the image at the given app-private path. Completes with an empty list
   * when no text is recognized.
   */
  CompletableFuture<List<RecognizedLine>> recognize(String imagePath);

  /** Releases recognizer resources. Safe to call more than once. */
  void close();
}
