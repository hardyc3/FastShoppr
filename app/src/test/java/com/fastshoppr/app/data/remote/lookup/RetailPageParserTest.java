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
package com.fastshoppr.app.data.remote.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.StoreBrand;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

public class RetailPageParserTest {

  @Test
  public void firstProductUrlPicksFirstMatchingRetailProductLink() throws Exception {
    String html = fixture("smiths-search.html");

    assertEquals(
        "https://www.smithsfoodanddrug.com/p/butterball-fresh-whole-turkey/0022001300000",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "smithsfoodanddrug.com",
            "/p/"));
  }

  @Test
  public void firstProductUrlIgnoresOffHostLinks() throws Exception {
    String html = fixture("smiths-search.html");

    assertNull(
        RetailPageParser.firstProductUrl(
            html, "https://www.smithsfoodanddrug.com/search?query=milk", "example.test", "/p/"));
  }

  @Test
  public void firstProductUrlRequiresHttps() throws Exception {
    String html =
        "<html><body><a href=\"http://www.smithsfoodanddrug.com/p/Unsafe/1\">Unsafe</a>"
            + "<a href=\"https://www.smithsfoodanddrug.com/p/Safe/2\">Safe</a></body></html>";

    assertEquals(
        "https://www.smithsfoodanddrug.com/p/Safe/2",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "smithsfoodanddrug.com",
            "/p/"));
  }

  @Test
  public void queryAwareFirstProductUrlSkipsUnrelatedCarousel() throws Exception {
    String html = fixture("search-carousel.html");

    assertEquals(
        "https://www.smithsfoodanddrug.com/p/milk-crate/204793156",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "smithsfoodanddrug.com",
            "/p/",
            "milk"));
  }

  @Test
  public void queryAwareFirstProductUrlSkipsSmithsCarouselProducts() throws Exception {
    String html = fixture("smiths-search.html");

    assertEquals(
        "https://www.smithsfoodanddrug.com/p/smith-s-1-lowfat-milk-gallon/0007042400071",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "smithsfoodanddrug.com",
            "/p/",
            "milk"));
  }

  @Test
  public void queryAwareFirstProductUrlUsesLiveSmithsSearchMarkup() throws Exception {
    String html = fixture("smiths-live-search.html");

    assertFalse(RetailPageParser.isBlockedPage(html));
    assertEquals(
        "https://www.smithsfoodanddrug.com/p/morton-iodized-table-salt/0002460001003",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=Morton%20Iodized%20Table%20Salt",
            "smithsfoodanddrug.com",
            "/p/",
            "Morton Iodized Table Salt"));
  }

  @Test
  public void queryAwareFirstProductUrlReturnsNullWithoutOverlap() throws Exception {
    String html = fixture("smiths-search.html");

    assertNull(
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=batteries",
            "smithsfoodanddrug.com",
            "/p/",
            "batteries"));
  }

  @Test
  public void queryAwareFirstProductUrlKeepsFirstMatchInsteadOfBestOverlap() {
    String html =
        "<html><body>"
            + "<a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a>"
            + "<a href=\"https://www.smithsfoodanddrug.com/p/Organic-Whole-Milk-Gallon/2\">"
            + "Organic Whole Milk Gallon</a>"
            + "</body></html>";

    assertEquals(
        "https://www.smithsfoodanddrug.com/p/Milk/1",
        RetailPageParser.firstProductUrl(
            html,
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "smithsfoodanddrug.com",
            "/p/",
            "milk"));
  }

  @Test
  public void aisleForDifferentStoreIsNotInferred() throws Exception {
    String html = "<html><body><p>Available at Other Town: Aisle B2</p></body></html>";

    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Smiths",
            "Payson");

    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void genericAisleWithoutProductTitleIsLowConfidence() throws Exception {
    String html = "<html><body><p>Aisle C3</p></body></html>";

    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/item/1",
            "User milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Smiths",
            "Payson");

    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("C3", found.getAisle());
    assertEquals("User milk", found.getProductName());
    assertTrue(found.getConfidence() < 0.6f);
  }

  @Test
  public void parsesVisibleAisleAndBayForSmithsProductPage() throws Exception {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            fixture("smiths-product-aisle.html"),
            "https://www.smithsfoodanddrug.com/p/milk/0007042400071",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Smiths",
            "Payson");

    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("A12", found.getAisle());
    assertEquals("3", found.getBay());
    assertEquals(LookupSource.SMITHS_HTTP, found.getSource());
  }

  @Test
  public void parsesLiveSmithsVisibleAisleMarkupWithoutEmbeddedBay() throws Exception {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            fixture("smiths-live-product-aisle.html"),
            "https://www.smithsfoodanddrug.com/p/morton-iodized-table-salt/0002460001003",
            "Morton Iodized Table Salt",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Example Marketplace",
            "Example City");

    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("26", found.getAisle());
    assertNull(found.getBay());
    assertEquals(
        "Morton® Iodized Table Salt, 26 oz - Smith’s Food and Drug", found.getProductName());
    assertEquals(0.7f, found.getConfidence(), 0.001f);
  }

  @Test
  public void returnsNotFoundForProductPageWithoutAisle() throws Exception {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            fixture("../smiths/product-no-public-aisle.html"),
            "https://www.smithsfoodanddrug.com/p/milk/0007042400071",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);

    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void punctuationOnlyAisleMatchIsIgnored() throws Exception {
    String html = "<html><body><p>Shop the apple aisle. More items below.</p></body></html>";

    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);

    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void detectsChallengePageBeforeReadingAisleText() throws Exception {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            fixture("search-blocked.html"),
            "https://www.smithsfoodanddrug.com/search?query=milk",
            "milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);

    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void isBlockedPageHandlesNullAndEmpty() {
    assertFalse(RetailPageParser.isBlockedPage(null));
    assertFalse(RetailPageParser.isBlockedPage(""));
    assertFalse(RetailPageParser.isBlockedPage("   "));
  }

  @Test
  public void isBlockedPageDetectsAllMarkers() {
    assertTrue(RetailPageParser.isBlockedPage("access denied"));
    assertTrue(RetailPageParser.isBlockedPage("errors.edgesuite.net"));
    assertTrue(RetailPageParser.isBlockedPage("human verification"));
    assertTrue(RetailPageParser.isBlockedPage("robot or human"));
    assertTrue(RetailPageParser.isBlockedPage("verify you are human"));
    assertTrue(RetailPageParser.isBlockedPage("request blocked"));
    assertTrue(RetailPageParser.isBlockedPage("oops!! something went wrong"));
  }

  @Test
  public void parseProductPageNullHtmlReturnsParserFailedError() {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            null,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Error);
    assertTrue(((StoreLookupResult.Error) result).getError() instanceof AppError.ParserFailed);
  }

  @Test
  public void parseProductPageBlankHtmlReturnsParserFailedError() {
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            "",
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Error);
  }

  @Test
  public void parseProductPageBlockedTitleMarkerReturnsBlocked() {
    String html =
        "<html><head><title>Access Denied - errors.edgesuite.net</title></head><body></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void storeAvailabilityLineMatchesStoreNameAndCity() {
    String html = "<html><body><p>Available at Smiths Payson: Aisle B2 bay 5</p></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Smiths",
            "Payson");
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("B2", found.getAisle());
    assertEquals("5", found.getBay());
    assertEquals(0.8f, found.getConfidence(), 0.001f);
  }

  @Test
  public void storeAvailabilityLineForDifferentStoreIsRejected() {
    String html =
        "<html><body><p>Available at Smiths Payson: Aisle B2 bay 5. Also at Other Town: Aisle C9.</p></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP,
            "Other Store",
            "Other City");
    // No matching store context for "Other Town", so no store line matched -> generic aisle scan
    // finds none -> NotFound
    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void parseProductPageReturnsMultipleCandidates() {
    String html = "<html><body><p>Aisle A1 bay 1</p><p>Aisle A2 bay 2</p></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Multiple);
    StoreLookupResult.Multiple multiple = (StoreLookupResult.Multiple) result;
    assertEquals(2, multiple.getCandidates().size());
  }

  @Test
  public void metaOgTitleFallsBackToPageTitle() {
    String html =
        "<html><head><meta property=\"og:title\" content=\"Organic Whole Milk\"/><title>Milk - Smiths</title></head><body><p>Aisle C3</p></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "User milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("Organic Whole Milk", ((StoreLookupResult.Found) result).getProductName());
    assertTrue(foundPageHasProductName(((StoreLookupResult.Found) result).getConfidence()));
  }

  @Test
  public void firstProductUrlHandlesNullAndEmptyInputs() {
    assertNull(RetailPageParser.firstProductUrl(null, "https://x.com/s", "x.com", "/p/"));
    assertNull(RetailPageParser.firstProductUrl("", "https://x.com/s", "x.com", "/p/"));
    assertNull(RetailPageParser.firstProductUrl("html", null, "x.com", "/p/"));
    assertNull(RetailPageParser.firstProductUrl("html", "https://x.com/s", null, "/p/"));
    assertNull(RetailPageParser.firstProductUrl("html", "https://x.com/s", "x.com", null));
  }

  @Test
  public void isProductUrlRejectsNonHttpsAndWrongHost() {
    // These are private; exercise through firstProductUrl which returns null when no valid product
    // URL.
    String nonHttps = "<a href=\"http://www.smithsfoodanddrug.com/p/Item/1\">Item</a>";
    assertNull(
        RetailPageParser.firstProductUrl(
            nonHttps, "https://x.com/s", "smithsfoodanddrug.com", "/p/"));

    String wrongHost = "<a href=\"https://www.evil.com/p/Item/1\">Item</a>";
    assertNull(
        RetailPageParser.firstProductUrl(
            wrongHost, "https://x.com/s", "smithsfoodanddrug.com", "/p/"));

    String missingToken = "<a href=\"https://www.smithsfoodanddrug.com/c/Category/1\">Category</a>";
    assertNull(
        RetailPageParser.firstProductUrl(
            missingToken, "https://x.com/s", "smithsfoodanddrug.com", "/p/"));
  }

  @Test
  public void canonicalMatchesPluralAndSingular() {
    // "towels" canonicalizes to "towel"; query "towel" should match candidate "towels".
    String html =
        "<html><body><a href=\"https://www.smithsfoodanddrug.com/p/Bath-Towels/1\">Bath Towels</a></body></html>";
    assertEquals(
        "https://www.smithsfoodanddrug.com/p/Bath-Towels/1",
        RetailPageParser.firstProductUrl(
            html, "https://www.smithsfoodanddrug.com/s", "smithsfoodanddrug.com", "/p/", "towel"));
  }

  @Test
  public void overlapCountsSharedTokens() {
    // Query tokens that share nothing with the candidate -> no safe match -> null.
    String html =
        "<html><body><a href=\"https://www.smithsfoodanddrug.com/p/It/1\">It</a></body></html>";
    assertNull(
        RetailPageParser.firstProductUrl(
            html, "https://x.com/s", "smithsfoodanddrug.com", "/p/", "cheese"));
  }

  @Test
  public void punctuationOnlyAisleAndShortTokenAisleIgnored() {
    String html = "<html><body><p>aisle . bay /</p><p>Aisle A1 bay 1</p></body></html>";
    StoreLookupResult result =
        RetailPageParser.parseProductPage(
            html,
            "https://www.smithsfoodanddrug.com/p/milk/1",
            "Milk",
            StoreBrand.SMITHS,
            LookupSource.SMITHS_HTTP);
    assertTrue(result instanceof StoreLookupResult.Found);
    assertEquals("A1", ((StoreLookupResult.Found) result).getAisle());
  }

  private static boolean foundPageHasProductName(float confidence) {
    return confidence == 0.7f || confidence == 0.9f;
  }

  private static String fixture(String name) throws IOException {
    Path path = Path.of("src/test/resources/fixtures/retail", name);
    if (!Files.exists(path)) {
      path = Path.of("app/src/test/resources/fixtures/retail", name);
    }
    return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
  }
}
