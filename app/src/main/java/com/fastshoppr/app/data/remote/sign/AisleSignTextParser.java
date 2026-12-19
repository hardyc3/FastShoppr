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
package com.fastshoppr.app.data.remote.sign;

import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import com.fastshoppr.app.domain.port.AisleSignOcrParser;
import com.fastshoppr.app.domain.text.TextNormalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;

/**
 * Converts ML Kit recognized text lines into candidate aisle-sign rows. Pure parsing, no network.
 * Each recognized line yields one candidate. A labelled or leading aisle value is parsed when
 * present; lines without one remain editable and require the user to type an aisle before saving.
 */
public final class AisleSignTextParser implements AisleSignOcrParser {

  private static final Pattern LABELLED_AISLE =
      Pattern.compile("(?i)\\baisle\\s*(?:#|no\\.?\\s*)?([A-Z]?\\d+[A-Z]?)\\b");
  private static final Pattern LEADING_AISLE = Pattern.compile("^\\s*([A-Z]?\\d+[A-Z]?)\\b");
  private static final Pattern LABELLED_BAY =
      Pattern.compile("(?i)\\b(?:bay|section)\\s*#?\\s*([A-Z0-9-]+)\\b");

  @Inject
  public AisleSignTextParser() {}

  /**
   * Parses recognized lines into candidate sign rows, preserving input order. One candidate per
   * recognized line.
   */
  @Override
  public List<AisleSignCandidate> parse(List<RecognizedLine> lines) {
    List<AisleSignCandidate> candidates = new ArrayList<>();
    if (lines == null) {
      return candidates;
    }
    for (RecognizedLine line : lines) {
      if (line == null) {
        continue;
      }
      candidates.add(parseLine(line));
    }
    return candidates;
  }

  private static AisleSignCandidate parseLine(RecognizedLine line) {
    String text = line.getText();
    String cleaned = TextNormalizer.collapseWhitespace(text == null ? "" : text);
    Matcher labelled = LABELLED_AISLE.matcher(cleaned);
    Matcher leading = LEADING_AISLE.matcher(cleaned);
    Matcher aisleMatcher = labelled.find() ? labelled : (leading.find() ? leading : null);
    if (aisleMatcher != null) {
      String aisle = aisleMatcher.group(1).toUpperCase(Locale.US);
      String remaining =
          (cleaned.substring(0, aisleMatcher.start()) + " " + cleaned.substring(aisleMatcher.end()))
              .trim();
      Matcher bayMatcher = LABELLED_BAY.matcher(remaining);
      String bay = null;
      if (bayMatcher.find()) {
        bay = bayMatcher.group(1);
        remaining =
            (remaining.substring(0, bayMatcher.start())
                    + " "
                    + remaining.substring(bayMatcher.end()))
                .trim();
      }
      remaining = remaining.replaceAll("^[\\s:|·•,.-]+|[\\s:|·•,.-]+$", "");
      String category = TextNormalizer.collapseWhitespace(remaining);
      return new AisleSignCandidate(
          cleaned, category, aisle, bay, normalizedConfidence(line.getConfidence()));
    }
    // No aisle number detected; the user must type one before the row can be saved.
    return new AisleSignCandidate(
        cleaned, cleaned, null, null, normalizedConfidence(line.getConfidence()));
  }

  private static float normalizedConfidence(float confidence) {
    return confidence < 0.0f || !Float.isFinite(confidence) ? 0.5f : confidence;
  }
}
