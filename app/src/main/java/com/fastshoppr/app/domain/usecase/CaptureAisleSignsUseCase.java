/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import com.fastshoppr.app.domain.port.AisleSignOcrParser;
import java.util.List;
import javax.inject.Inject;

/**
 * Converts OCR-recognized lines into candidate aisle-sign rows awaiting user confirmation. Runs on
 * the calling thread; no Android, no network.
 */
public final class CaptureAisleSignsUseCase {

  private final AisleSignOcrParser parser;

  @Inject
  public CaptureAisleSignsUseCase(AisleSignOcrParser parser) {
    this.parser = parser;
  }

  /**
   * One candidate per recognized line, preserving order. Aisle is null when no digit is detected.
   */
  public List<AisleSignCandidate> execute(List<RecognizedLine> lines) {
    return parser.parse(lines);
  }
}
