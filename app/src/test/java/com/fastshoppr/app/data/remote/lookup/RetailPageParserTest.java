/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.data.remote.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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

  private static String fixture(String name) throws IOException {
    Path path = Path.of("src/test/resources/fixtures/retail", name);
    if (!Files.exists(path)) {
      path = Path.of("app/src/test/resources/fixtures/retail", name);
    }
    return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
  }
}
