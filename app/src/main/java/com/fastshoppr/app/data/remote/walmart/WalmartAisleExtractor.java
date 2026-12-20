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
package com.fastshoppr.app.data.remote.walmart;

import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.model.LookupSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts Walmart aisle/location candidates from rendered page content or __NEXT_DATA__ JSON. */
public final class WalmartAisleExtractor {

  private static final Pattern NEXT_DATA =
      Pattern.compile(
          "<script[^>]*id=[\"']__NEXT_DATA__[\"'][^>]*>(.*?)</script>",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern AISLE_TOKEN =
      Pattern.compile("(?i)\\b(?:aisle|location)\\s*[:#]?\\s*([A-Z0-9-]{1,10})\\b");
  private static final String KEY_LOCATION = "location";
  private static final String KEY_LOCATION_UPPER = "Location";
  private static final String KEY_PRODUCT_LOCATION = "productLocation";

  /**
   * Calculates confidence from observable extraction evidence. Higher confidence when extraction
   * includes structured JSON with concrete aisle/location field AND product metadata (name/URL).
   * Lower confidence for regex-only fallback, and further reduced when extraction is ambiguous
   * (multiple candidates, missing product metadata, unverified store context).
   */
  private static float calculateConfidence(
      boolean hasProductName,
      boolean hasProductUrl,
      boolean hasDisplayValue,
      boolean hasZoneAndAisle,
      int candidateCount) {
    // Structured JSON with product metadata gets highest confidence
    if (hasProductName && hasProductUrl && hasDisplayValue) {
      return 0.9f;
    }
    // Structured JSON with displayValue but partial/missing metadata
    if (hasDisplayValue) {
      return hasProductName || hasProductUrl ? 0.8f : 0.75f;
    }
    // Aisle/zone extraction without displayValue
    if (hasZoneAndAisle) {
      return 0.85f;
    }
    // Regex-only fallback: lowest confidence, marked reviewable when ambiguous
    if (candidateCount > 1) {
      return 0.3f; // multiple candidates -> review
    }
    if (candidateCount == 1) {
      return 0.5f; // single regex fallback
    }
    // No extraction evidence
    return 0.1f;
  }

  private WalmartAisleExtractor() {}

  public static StoreLookupResult extractFromPage(String htmlOrJson) {
    if (htmlOrJson == null || htmlOrJson.isBlank()) {
      return new StoreLookupResult.Error(new AppError.ParserFailed("Empty response"));
    }
    String lower = htmlOrJson.toLowerCase(Locale.US);
    if (isBlockedPage(lower)) {
      return new StoreLookupResult.Blocked(
          "Walmart challenge or sign-in page. Open the Walmart store page, complete verification,"
              + " then retry.");
    }

    List<String> jsonBlobs = new ArrayList<>();
    Matcher m = NEXT_DATA.matcher(htmlOrJson);
    while (m.find()) {
      jsonBlobs.add(m.group(1));
    }
    String trimmed = htmlOrJson.trim();
    if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
      jsonBlobs.add(trimmed);
    }

    // Page-level aggregation: for generic queries (e.g. "bread") return the aisle that appears most
    // often across all products on the search page, not a single product's aisle.
    List<String> allLocations = new ArrayList<>();
    for (String json : jsonBlobs) {
      try {
        JsonElement root = JsonParser.parseString(json);
        collectLocationValues(root, allLocations);
      } catch (Exception ignored) {
        // try next blob
      }
    }
    if (!allLocations.isEmpty()) {
      return resolveMostCommonAisle(allLocations);
    }

    // Fallback: per-product extraction (specific product pages, structured data without repetition)
    List<StoreLookupResult.Found> found = new ArrayList<>();
    for (String json : jsonBlobs) {
      try {
        JsonElement root = JsonParser.parseString(json);
        collectFromJson(root, found);
      } catch (Exception ignored) {
        // try next blob
      }
    }
    // fallback: regex scan text for aisle mentions
    if (found.isEmpty()) {
      Matcher am = AISLE_TOKEN.matcher(stripTags(htmlOrJson));
      int regexCandidateCount = 0;
      while (am.find()) {
        String aisle = am.group(1);
        if (aisle != null && !aisle.isBlank()) {
          regexCandidateCount++;
        }
      }
      // Add at most one regex fallback entry to avoid flooding; confidence reflects evidence
      // quality
      if (regexCandidateCount > 0) {
        found.add(
            new StoreLookupResult.Found(
                /* aisle= */ null,
                /* bay= */ null,
                /* name= */ null,
                /* url= */ null,
                calculateConfidence(
                    /* hasProductName= */ false,
                    /* hasProductUrl= */ false,
                    /* hasDisplayValue= */ false,
                    /* hasZoneAndAisle= */ false,
                    /* candidateCount= */ regexCandidateCount),
                LookupSource.WALMART_WEBVIEW));
      }
    }

    List<StoreLookupResult.Found> unique = dedupe(found);
    if (unique.isEmpty()) {
      if (lower.contains("out of stock") || lower.contains("not sold at")) {
        return new StoreLookupResult.NotFound("Item not stocked locally.");
      }
      return new StoreLookupResult.NotFound("No aisle/location found.");
    }
    if (unique.size() == 1) {
      return unique.get(0);
    }
    // Multiple candidates -> NEEDS_REVIEW per spec (Multiple result)
    return new StoreLookupResult.Multiple(unique);
  }

  /**
   * Walks the JSON tree collecting every product location display value (e.g. "J23") from {@code
   * productLocationDisplayValue} and {@code productLocation[].displayValue}.
   */
  private static void collectLocationValues(JsonElement element, List<String> out) {
    if (element == null || element.isJsonNull()) {
      return;
    }
    if (element.isJsonObject()) {
      JsonObject obj = element.getAsJsonObject();
      String dv = firstString(obj, "productLocationDisplayValue");
      if (dv != null && !dv.isBlank()) {
        out.add(dv.trim());
      }
      JsonElement locArr = firstElement(obj, KEY_PRODUCT_LOCATION, KEY_LOCATION_UPPER);
      if (locArr != null && locArr.isJsonArray()) {
        for (JsonElement le : locArr.getAsJsonArray()) {
          if (!le.isJsonObject()) {
            continue;
          }
          String locDv = firstString(le.getAsJsonObject(), "displayValue", "LocationDisplayValue");
          if (locDv != null && !locDv.isBlank()) {
            out.add(locDv.trim());
          }
        }
      }
      for (String key : obj.keySet()) {
        collectLocationValues(obj.get(key), out);
      }
      return;
    }
    if (element.isJsonArray()) {
      JsonArray arr = element.getAsJsonArray();
      for (JsonElement e : arr) {
        collectLocationValues(e, out);
      }
    }
  }

  /**
   * Returns the aisle that appears most often across all products. Confidence is the dominance
   * ratio (count / total), traced to real extraction evidence. On a tie, returns the first aisle
   * seen (insertion order), so {@code j23, j23, j24, j24, h1} yields {@code j23}.
   */
  private static StoreLookupResult resolveMostCommonAisle(List<String> allLocations) {
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (String loc : allLocations) {
      counts.merge(loc, 1, Integer::sum);
    }
    int total = allLocations.size();
    int maxCount = 0;
    for (int c : counts.values()) {
      if (c > maxCount) {
        maxCount = c;
      }
    }
    // First aisle (insertion order = first occurrence) with max count wins ties.
    String winner = null;
    for (Map.Entry<String, Integer> e : counts.entrySet()) {
      if (e.getValue() == maxCount) {
        winner = e.getKey();
        break;
      }
    }
    float confidence = Math.min(0.9f, maxCount / (float) total);
    return new StoreLookupResult.Found(
        winner, null, null, null, confidence, LookupSource.WALMART_WEBVIEW);
  }

  /** Challenge-page markers that are specific enough not to match Walmart's normal page chrome. */
  private static final String[] BLOCKED_PAGE_MARKERS = {
    "robot or human",
    "id=\"px-captcha\"",
    "id='px-captcha'",
    "verify you are human",
    "unusual traffic",
    "please verify",
    "access denied",
    "sign in to continue",
    "sign-in required",
    "please sign in",
    "too many requests"
  };

  public static boolean isBlockedPage(String lowerHtml) {
    if (lowerHtml == null) {
      return false;
    }
    // Walmart ships PerimeterX scripts and CSP allowlist entries (*.perimeterx.net, *.px-cdn.net)
    // on normal pages, so the vendor name is not a challenge signal. Match the challenge UI and
    // block markers only.
    for (String marker : BLOCKED_PAGE_MARKERS) {
      if (lowerHtml.contains(marker)) {
        return true;
      }
    }
    return false;
  }

  private static void collectFromJson(JsonElement element, List<StoreLookupResult.Found> out) {
    if (element == null || element.isJsonNull()) {
      return;
    }
    if (element.isJsonObject()) {
      JsonObject obj = element.getAsJsonObject();
      // Common patterns: location.displayValue / storeLocation / aisle info on items
      String aisle = firstString(obj, "aisle", "aisleId");
      String bay = firstString(obj, "bay");
      String locDisplay = firstString(obj, "LocationDisplayValue", "productLocationDisplayValue");
      if (locDisplay != null && aisle == null) {
        aisle = locDisplay;
      }
      JsonElement locArr =
          firstElement(obj, KEY_LOCATION_UPPER, KEY_LOCATION, KEY_PRODUCT_LOCATION);
      boolean handledLocation = false;
      if (locArr != null && locArr.isJsonArray()) {
        handledLocation = true;
        for (JsonElement le : locArr.getAsJsonArray()) {
          if (!le.isJsonObject()) {
            continue;
          }
          JsonObject lo = le.getAsJsonObject();
          String dv = firstString(lo, "displayValue", "LocationDisplayValue");
          String a = firstString(lo, "aisle", "zoneAisle");
          JsonElement nestedAisle = firstElement(lo, "aisle");
          if (a == null && nestedAisle != null && nestedAisle.isJsonObject()) {
            JsonObject ao = nestedAisle.getAsJsonObject();
            String zone = firstString(ao, "zone");
            String num = firstString(ao, "aisle");
            if (zone != null && num != null) {
              a = zone + num;
            } else if (num != null) {
              a = num;
            }
          }
          String chosen = dv != null ? dv : a;
          if (chosen != null) {
            String name = firstString(obj, "name", "productName", "title");
            String url = firstString(obj, "canonicalUrl", "productPageUrl", "url");
            boolean hasProductName = name != null && !name.isBlank();
            boolean hasProductUrl = url != null && !url.isBlank();
            boolean hasDisplayValue = dv != null && !dv.isBlank();
            boolean hasZoneAndAisle = a != null && !a.isBlank();
            out.add(
                new StoreLookupResult.Found(
                    chosen.trim(),
                    bay,
                    name,
                    url,
                    calculateConfidence(
                        hasProductName, hasProductUrl, hasDisplayValue, hasZoneAndAisle, 1),
                    LookupSource.WALMART_WEBVIEW));
          }
        }
      } else if (aisle != null || locDisplay != null) {
        String chosen = locDisplay != null ? locDisplay : aisle;
        String name = firstString(obj, "name", "productName", "title");
        String url = firstString(obj, "canonicalUrl", "productPageUrl", "url");
        boolean hasProductName = name != null && !name.isBlank();
        boolean hasProductUrl = url != null && !url.isBlank();
        boolean hasDisplayValue = locDisplay != null && !locDisplay.isBlank();
        boolean hasZoneAndAisle = aisle != null && !aisle.isBlank();
        out.add(
            new StoreLookupResult.Found(
                chosen.trim(),
                bay,
                name,
                url,
                calculateConfidence(
                    hasProductName, hasProductUrl, hasDisplayValue, hasZoneAndAisle, 1),
                LookupSource.WALMART_WEBVIEW));
      }

      for (String key : obj.keySet()) {
        if (handledLocation && isLocationKey(key)) {
          continue;
        }
        collectFromJson(obj.get(key), out);
      }
      return;
    }
    if (element.isJsonArray()) {
      JsonArray arr = element.getAsJsonArray();
      for (JsonElement e : arr) {
        collectFromJson(e, out);
      }
    }
  }

  private static boolean isLocationKey(String key) {
    return KEY_LOCATION.equalsIgnoreCase(key) || KEY_PRODUCT_LOCATION.equalsIgnoreCase(key);
  }

  private static JsonElement firstElement(JsonObject obj, String... keys) {
    for (String key : keys) {
      JsonElement exact = obj.get(key);
      if (exact != null) {
        return exact;
      }
    }
    for (String key : keys) {
      for (String candidate : obj.keySet()) {
        if (!candidate.equals(key) && candidate.equalsIgnoreCase(key)) {
          JsonElement value = obj.get(candidate);
          if (value != null) {
            return value;
          }
        }
      }
    }
    return null;
  }

  private static String firstString(JsonObject obj, String... keys) {
    for (String key : keys) {
      String value = primitiveString(obj.get(key));
      if (value != null) {
        return value;
      }
    }
    for (String key : keys) {
      for (String candidate : obj.keySet()) {
        if (!candidate.equals(key) && candidate.equalsIgnoreCase(key)) {
          String value = primitiveString(obj.get(candidate));
          if (value != null) {
            return value;
          }
        }
      }
    }
    return null;
  }

  private static String primitiveString(JsonElement element) {
    if (element == null || !element.isJsonPrimitive()) {
      return null;
    }
    try {
      String value = element.getAsString();
      if (value != null && !value.trim().isEmpty()) {
        return value.trim();
      }
    } catch (Exception ignored) {
      // Non-string primitive; skip it.
    }
    return null;
  }

  private static List<StoreLookupResult.Found> dedupe(List<StoreLookupResult.Found> found) {
    // Dedupe primarily by location; prefer entries with richer product metadata.
    Map<String, StoreLookupResult.Found> byLocation = new LinkedHashMap<>();
    for (StoreLookupResult.Found f : found) {
      String locKey = (safe(f.getAisle()) + "|" + safe(f.getBay())).toLowerCase(Locale.US);
      StoreLookupResult.Found existing = byLocation.get(locKey);
      if (existing == null || richness(f) > richness(existing)) {
        byLocation.put(locKey, f);
      }
    }
    List<StoreLookupResult.Found> out = new ArrayList<>(byLocation.values());
    // cap to avoid noisy multiples from deep JSON walks
    if (out.size() > 5) {
      return out.subList(0, 5);
    }
    return out;
  }

  private static int richness(StoreLookupResult.Found f) {
    int score = 0;
    if (f.getProductName() != null && !f.getProductName().isBlank()) {
      score += 2;
    }
    if (f.getProductUrl() != null && !f.getProductUrl().isBlank()) {
      score += 1;
    }
    if (f.getConfidence() != null) {
      score += 1;
    }
    return score;
  }

  private static String safe(String v) {
    return v == null ? "" : v.trim();
  }

  private static String stripTags(String html) {
    return html.replaceAll("<[^>]+>", " ");
  }
}
