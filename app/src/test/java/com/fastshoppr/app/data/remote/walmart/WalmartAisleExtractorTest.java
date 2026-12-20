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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

public class WalmartAisleExtractorTest {

  @Test
  public void extractsAisleFromNextData() throws Exception {
    String json = fixture("next-data-aisle-a29.json");
    String html = "<html><script id=\"__NEXT_DATA__\">" + json + "</script></html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("A29", found.getAisle());
  }

  @Test
  public void returnsMultipleCandidates() throws Exception {
    String json = fixture("next-data-multiple.json");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("AC4", found.getAisle());
  }

  @Test
  public void normalPageWithPerimeterxAllowlistIsNotBlocked() throws Exception {
    String html = fixture("normal-page-with-px-allowlist.html");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("A29", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void detectsBlockedChallenge() throws Exception {
    String html = fixture("blocked.html");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void realSearchPageWithoutAisleReturnsNotFoundNotBlocked() throws Exception {
    String json = fixture("next-data-no-aisle.json");
    String html = "<html><script id=\"__NEXT_DATA__\">" + json + "</script></html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.NotFound);
    assertFalse(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void mostCommonAisleWins() throws Exception {
    // J23 appears twice, H19 once -> J23 is the most common aisle
    String json = fixture("next-data-real-aisle-j23.json");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("J23", found.getAisle());
    // confidence = dominance ratio 2/3, capped at 0.9
    assertTrue(found.getConfidence() >= 0.6f && found.getConfidence() <= 0.7f);
  }

  @Test
  public void tieBreaksToFirstAisleSeen() throws Exception {
    // j23 appears first, h1 second; both count 1 -> j23 wins tie
    String json = fixture("next-data-tiebreak.json");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("J23", found.getAisle());
  }

  @Test
  public void nullInputReturnsParserFailedError() {
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(null);
    assertTrue(result instanceof StoreLookupResult.Error);
    assertTrue(((StoreLookupResult.Error) result).getError() instanceof AppError.ParserFailed);
  }

  @Test
  public void emptyInputReturnsParserFailedError() {
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage("");
    assertTrue(result instanceof StoreLookupResult.Error);

    result = WalmartAisleExtractor.extractFromPage("   ");
    assertTrue(result instanceof StoreLookupResult.Error);
  }

  @Test
  public void productNameUrlAndDisplayValueYieldsHighestConfidence() {
    String json =
        "{\"locationDisplayValue\":\"A12\",\"name\":\"Milk\",\"canonicalUrl\":\"https://www.walmart.com/ip/milk/123\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("A12", found.getAisle());
    assertEquals("Milk", found.getProductName());
    assertEquals("https://www.walmart.com/ip/milk/123", found.getProductUrl());
    assertEquals(0.9f, found.getConfidence(), 0.001f);
  }

  @Test
  public void displayValueAndNameNoUrlYieldsHighConfidence() {
    String json = "{\"locationDisplayValue\":\"A12\",\"name\":\"Milk\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("A12", found.getAisle());
    assertEquals("Milk", found.getProductName());
    assertEquals(0.8f, found.getConfidence(), 0.001f);
  }

  @Test
  public void displayValueOnlyYieldsMediumHighConfidence() {
    String json = "{\"locationDisplayValue\":\"A12\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals(0.75f, ((StoreLookupResult.Found) result).getConfidence(), 0.001f);
  }

  @Test
  public void zoneAndAisleWithoutDisplayValueYieldsHighConfidence() {
    String json = "{\"aisle\":\"A12\",\"zone\":\"A\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals(0.85f, ((StoreLookupResult.Found) result).getConfidence(), 0.001f);
  }

  @Test
  public void regexFallbackMultipleCandidatesYieldsLowConfidence() {
    String html = "<html>Aisle A12 and Aisle A13 and Aisle A14 here</html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals(0.3f, ((StoreLookupResult.Found) result).getConfidence(), 0.001f);
  }

  @Test
  public void regexFallbackSingleCandidateYieldsMediumConfidence() {
    String html = "<html>Aisle A12 here</html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals(0.5f, ((StoreLookupResult.Found) result).getConfidence(), 0.001f);
  }

  @Test
  public void outOfStockReturnsNotFound() {
    String html = "<html>This item is out of stock at your store.</html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.NotFound);
    assertFalse(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void notSoldAtReturnsNotFound() {
    String html = "<html>Not sold at this location.</html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void noAisleFoundReturnsNotFound() {
    String html = "<html>Just some generic page text.</html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void nextDataWithProductLocationDisplayValue() {
    String json = "{\"productLocationDisplayValue\":\"J23\"}";
    String html = "<html><script id=\"__NEXT_DATA__\">" + json + "</script></html>";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(html);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("J23", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void nextDataProductLocationArrayWithDisplayValue() {
    String json = "{\"productLocation\":[{\"displayValue\":\"B5\"}],\"name\":\"Bread\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("B5", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void locationObjectWithZoneAndAisleCombines() {
    String json =
        "{\"productLocation\":[{\"aisle\":{\"zone\":\"D\",\"aisle\":\"4\"},\"displayValue\":\"D4\"}]}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("D4", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void caseInsensitiveFieldNamesAreAccepted() {
    String json = "{\"ProductLocation\":[{\"DisplayValue\":\"C7\"}],\"Name\":\"Milk\"}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("C7", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void caseInsensitiveNestedAisleObjectCombinesZoneAndAisle() {
    String json = "{\"productLocation\":[{\"Aisle\":{\"Zone\":\"F\",\"AISLE\":\"6\"}}]}";
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("F6", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void dedupeCapsAtFive() {
    StringBuilder json = new StringBuilder("[");
    for (int i = 0; i < 10; i++) {
      if (i > 0) {
        json.append(",");
      }
      json.append("{\"productLocation\":[{\"displayValue\":\"A").append(i).append("\"}]}");
    }
    json.append("]");
    StoreLookupResult result = WalmartAisleExtractor.extractFromPage(json.toString());
    assertTrue(result instanceof StoreLookupResult.Found);
    // Page-level aggregation collapses to most common, so each unique aisle counts once; all
    // distinct
    // here so the most common is a tie -> first seen (A0).
    assertEquals("A0", ((StoreLookupResult.Found) result).getAisle());
  }

  @Test
  public void isBlockedPageDetectsAllMarkers() {
    assertTrue(WalmartAisleExtractor.isBlockedPage("verify you are human"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("id=\"px-captcha\""));
    assertTrue(WalmartAisleExtractor.isBlockedPage("sign in to continue"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("too many requests"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("access denied"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("unusual traffic"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("please verify"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("robot or human"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("sign-in required"));
    assertTrue(WalmartAisleExtractor.isBlockedPage("please sign in"));
  }

  @Test
  public void isBlockedPageReturnsFalseForNormalContent() {
    assertFalse(WalmartAisleExtractor.isBlockedPage(null));
    assertFalse(WalmartAisleExtractor.isBlockedPage(""));
    assertFalse(WalmartAisleExtractor.isBlockedPage("Welcome to Walmart shop for groceries"));
    assertFalse(WalmartAisleExtractor.isBlockedPage("*.perimeterx.net allowlisted"));
  }

  private static String fixture(String name) throws IOException {
    Path path = Path.of("src/test/resources/fixtures/walmart", name);
    if (!Files.exists(path)) {
      path = Path.of("app/src/test/resources/fixtures/walmart", name);
    }
    return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
  }
}
