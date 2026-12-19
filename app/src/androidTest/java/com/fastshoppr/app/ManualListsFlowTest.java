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
package com.fastshoppr.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.fastshoppr.app.testing.StoreLabelMatchers.label;
import static com.fastshoppr.app.testing.StoreLabelMatchers.withSpinnerValue;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import androidx.recyclerview.widget.RecyclerView;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.preferences.SettingsPreferences;
import com.fastshoppr.app.di.LookupModule;
import com.fastshoppr.app.domain.lookup.LookupCandidatesCodec;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.SortDirection;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.model.StoreLocatorPages;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.testing.FakeClock;
import com.fastshoppr.app.testing.FakeStoreLookupService;
import com.fastshoppr.app.ui.listdetail.ListDetailAdapter;
import com.fastshoppr.app.ui.listdetail.ListDetailRow;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.UninstallModules;
import dagger.hilt.components.SingletonComponent;
import dagger.multibindings.IntoSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@UninstallModules(LookupModule.class)
@RunWith(AndroidJUnit4.class)
public final class ManualListsFlowTest {

  private static final String EGGS_ITEM_ID = "item-eggs";

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject FastShopprDatabase database;

  @Inject SettingsPreferences settingsPreferences;

  @Inject StoreRepository storeRepository;

  @Inject SelectedStoreRepository selectedStoreRepository;

  @Inject ShoppingListRepository listRepository;

  @Inject ListItemRepository itemRepository;

  @Inject AisleCacheRepository cacheRepository;

  @Inject RejectedAisleResultRepository rejectionRepository;

  @Inject AisleLookupRepository lookupRepository;

  @Inject FakeStoreLookupService fakeStoreLookupService;

  @Before
  public void setUp() {
    hiltRule.inject();
    SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
    sqlite.execSQL("DELETE FROM list_items");
    sqlite.execSQL("DELETE FROM capture_sessions");
    sqlite.execSQL("DELETE FROM shopping_lists");
    sqlite.execSQL("DELETE FROM aisle_cache");
    sqlite.execSQL("DELETE FROM rejected_lookup_results");
    sqlite.execSQL("DELETE FROM stores WHERE isCustom = 1");
    fakeStoreLookupService.reset();
    fakeStoreLookupService.setAisle("eggs", "A40");
    settingsPreferences.setSortDirection(SortDirection.ASC);
    settingsPreferences.setLastUsedStoreId(null);
    settingsPreferences.setDefaultStoreId(null);
    for (StoreBrand brand : StoreLocatorPages.brandOrder()) {
      selectedStoreRepository.clear(brand);
    }
  }

  @Test
  public void createListAddEditCheckAndSortItems() {
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
      waitFor(
          () -> onFocusedView(withText(R.string.lists_empty_title)).check(matches(isDisplayed())));
      onFocusedView(withId(R.id.create_list_button)).perform(click());
      onFocusedView(withText(android.R.string.ok)).perform(click());

      waitFor(() -> onFocusedView(withId(R.id.list_detail_name)).check(matches(isDisplayed())));

      // Empty list shows no store sections until a store is added.
      waitForText(R.string.no_stores);
      onFocusedView(withId(R.id.add_store_button)).perform(click());
      Espresso.onView(withId(R.id.store_name_input))
          .inRoot(isDialog())
          .perform(replaceText("Corner Market"), pressImeActionButton());

      waitForContentDescription("Add item to Corner Market");
      onFocusedView(withContentDescription("Add item to Corner Market"))
          .perform(replaceText("milk"), clickAddItemButton());
      waitForItemText("milk");

      onFocusedView(withId(R.id.list_detail_recycler))
          .perform(
              RecyclerViewActions.actionOnItem(
                  hasDescendant(itemTextMatcher("milk")),
                  clickChildViewWithId(R.id.item_overflow)));
      onFocusedView(withText(R.string.set_aisle)).perform(click());
      onFocusedView(withId(R.id.dialog_aisle_input)).perform(replaceText("A12"));
      onFocusedView(withText(R.string.save)).perform(click());
      waitForText("Aisle A12");

      clickItemCheckbox("milk");
      checkItemCheckbox("milk", true);

      onFocusedView(withId(R.id.sort_toggle_button)).perform(click());
      onFocusedView(withId(R.id.sort_toggle_button))
          .check(matches(withContentDescription(R.string.sort_descending)));

      onFocusedView(withId(R.id.list_detail_recycler))
          .perform(
              RecyclerViewActions.actionOnItem(
                  hasDescendant(itemTextMatcher("milk")),
                  clickChildViewWithId(R.id.item_overflow)));
      onFocusedView(withText(R.string.edit_item)).perform(click());
      onFocusedView(withId(R.id.raw_text_input)).check(matches(withText("milk")));
      onFocusedView(withId(R.id.raw_text_input)).perform(replaceText("milk 2%"));
      onFocusedView(withId(R.id.save_item_button)).perform(click());
      waitForItemText("milk 2%");

      onFocusedView(withContentDescription("Add item to Corner Market"))
          .perform(replaceText("eggs"));
      waitForText("eggs");
      scenario.recreate();
      waitForContentDescription("Add item to Corner Market");
      onFocusedView(withText("eggs")).check(matches(isDisplayed()));
    }
  }

  @Test
  public void addStoreDialogListsSupportedStoresAndStillCreatesCustomStore() {
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
      int storesBefore = storeRepository.getActive().size();
      waitFor(
          () -> onFocusedView(withText(R.string.lists_empty_title)).check(matches(isDisplayed())));
      onFocusedView(withId(R.id.create_list_button)).perform(click());
      onFocusedView(withText(android.R.string.ok)).perform(click());
      waitFor(() -> onFocusedView(withId(R.id.list_detail_name)).check(matches(isDisplayed())));
      waitForText(R.string.no_stores);

      onFocusedView(withId(R.id.add_store_button)).perform(click());
      onView(withId(R.id.store_spinner)).inRoot(isDialog()).check(matches(isDisplayed()));
      onView(withId(R.id.store_name_input)).inRoot(isDialog()).check(matches(isDisplayed()));
      onView(withId(R.id.store_spinner)).inRoot(isDialog()).perform(click());
      onView(withText("Smiths")).inRoot(isPlatformPopup()).check(matches(isDisplayed()));
      onView(withText("Walmart")).inRoot(isPlatformPopup()).perform(click());
      onView(withText(R.string.add_store_add)).inRoot(isDialog()).perform(click());

      waitForBranchPicker();
      onFocusedView(withId(R.id.branchBrandSpinner)).check(matches(withSpinnerValue("Walmart")));
      pressBack();
      waitForContentDescription("Add item to Walmart");
      assertEquals(
          "supported store must be reused", storesBefore, storeRepository.getActive().size());
      onFocusedView(withContentDescription("Add item to Walmart"))
          .perform(replaceText("milk"), clickAddItemButton());
      waitForItemText("milk");

      onFocusedView(withId(R.id.add_store_button)).perform(click());
      onView(withId(R.id.store_spinner)).inRoot(isDialog()).check(matches(isDisplayed()));
      onView(withId(R.id.store_name_input))
          .inRoot(isDialog())
          .perform(replaceText("Corner Market"), pressImeActionButton());

      waitForContentDescription("Add item to Corner Market");
      onView(withText(R.string.branch_picker_title)).check(doesNotExist());
      assertEquals(
          "custom name must create one new store",
          storesBefore + 1,
          storeRepository.getActive().size());
    }
  }

  @Test
  public void addStoreOpensPrefilledBranchPickerForEverySupportedBrand() {
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
      waitFor(
          () -> onFocusedView(withText(R.string.lists_empty_title)).check(matches(isDisplayed())));
      onFocusedView(withId(R.id.create_list_button)).perform(click());
      onFocusedView(withText(android.R.string.ok)).perform(click());
      waitFor(() -> onFocusedView(withId(R.id.list_detail_name)).check(matches(isDisplayed())));

      for (StoreBrand brand : StoreLocatorPages.brandOrder()) {
        String brandLabel = label(brand);
        onFocusedView(withId(R.id.add_store_button)).perform(click());
        onView(withId(R.id.store_spinner)).inRoot(isDialog()).perform(click());
        onView(withText(brandLabel)).inRoot(isPlatformPopup()).perform(click());
        onView(withText(R.string.add_store_add)).inRoot(isDialog()).perform(click());

        waitForBranchPicker();
        onFocusedView(withId(R.id.branchBrandSpinner)).check(matches(withSpinnerValue(brandLabel)));
        pressBack();
        waitForContentDescription("Add item to " + brandLabel);
      }
    }
  }

  @Test
  public void addStoreWithSavedBranchDoesNotOpenBranchPicker() {
    selectedStoreRepository.select(branch(StoreBrand.WALMART));
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
      waitFor(
          () -> onFocusedView(withText(R.string.lists_empty_title)).check(matches(isDisplayed())));
      onFocusedView(withId(R.id.create_list_button)).perform(click());
      onFocusedView(withText(android.R.string.ok)).perform(click());
      waitFor(() -> onFocusedView(withId(R.id.list_detail_name)).check(matches(isDisplayed())));
      waitForText(R.string.no_stores);

      onFocusedView(withId(R.id.add_store_button)).perform(click());
      onView(withId(R.id.store_spinner)).inRoot(isDialog()).perform(click());
      onView(withText("Walmart")).inRoot(isPlatformPopup()).perform(click());
      onView(withText(R.string.add_store_add)).inRoot(isDialog()).perform(click());

      waitForContentDescription("Add item to Walmart");
      onView(withText(R.string.branch_picker_title)).check(doesNotExist());
    }
  }

  @Test
  public void notRightPickerBlankCorrectionClearsAisleSortsUnknownLastAndRefreshKeepsRejection()
      throws Exception {
    Store walmart = seedCacheCorrectionItems(true);
    try (ActivityScenario<MainActivity> scenario = launchListDetail()) {
      waitForItemText("eggs");
      waitForItemText("milk");
      waitFor(
          () ->
              onFocusedView(withId(R.id.list_detail_recycler))
                  .check(
                      matches(
                          hasDescendant(
                              allOf(
                                  hasDescendant(itemTextMatcher("eggs")),
                                  hasDescendant(
                                      allOf(
                                          withId(R.id.item_lookup_source),
                                          withText(R.string.lookup_source_cache))))))));
      openCandidateMarkIncorrectDialog();

      onView(withText(R.string.mark_aisle_incorrect_confirm)).inRoot(isDialog()).perform(click());

      waitFor(
          () ->
              assertEquals(
                  LookupStatus.NOT_FOUND, itemRepository.getById(EGGS_ITEM_ID).getLookupStatus()));
      waitFor(
          () ->
              onFocusedView(withId(R.id.list_detail_recycler))
                  .check(
                      matches(
                          hasDescendant(
                              allOf(
                                  hasDescendant(itemTextMatcher("eggs")),
                                  hasDescendant(
                                      allOf(
                                          withId(R.id.item_aisle_chip),
                                          withText(R.string.no_aisle))))))));

      ListItem cleared = itemRepository.getById(EGGS_ITEM_ID);
      assertEquals("eggs", cleared.getRawText());
      assertNull(cleared.getAisle());
      assertNull(cleared.getBay());
      assertNull(cleared.getMatchedProductName());
      assertNull(cleared.getMatchedProductUrl());
      assertNull(cleared.getMatchConfidence());
      assertNull(cleared.getMatchCandidatesJson());
      assertNull(cleared.getLookupSource());
      assertNull(cacheRepository.find(walmart.getId(), "eggs"));
      assertEquals(
          1, rejectionRepository.findActiveByKey(walmart.getId(), "eggs", FakeClock.NOW).size());

      List<ListDetailRow> rows = snapshotRows(scenario);
      int milkIndex = itemRowIndex(rows, "milk");
      int attentionIndex = attentionRowIndex(rows);
      int eggsIndex = itemRowIndex(rows, "eggs");
      assertTrue("milk row should be present", milkIndex >= 0);
      assertTrue("attention header should follow resolved items", attentionIndex > milkIndex);
      assertTrue("cleared item should sort after attention header", eggsIndex > attentionIndex);

      onFocusedView(withId(R.id.list_detail_recycler))
          .perform(
              RecyclerViewActions.actionOnItem(
                  hasDescendant(itemTextMatcher("eggs")),
                  clickChildViewWithId(R.id.item_overflow)));
      waitFor(() -> onFocusedView(withText(R.string.refresh_lookup)).check(matches(isDisplayed())));
      onFocusedView(withText(R.string.refresh_lookup)).perform(click());

      waitFor(() -> assertEquals(1, fakeStoreLookupService.getLookupCount()));
      waitFor(
          () ->
              assertEquals(
                  LookupStatus.NOT_FOUND, itemRepository.getById(EGGS_ITEM_ID).getLookupStatus()));
      ListItem afterRefresh = itemRepository.getById(EGGS_ITEM_ID);
      assertNull(afterRefresh.getAisle());
      assertNull(afterRefresh.getLookupSource());
      assertEquals("eggs", afterRefresh.getRawText());
      assertEquals(
          1, rejectionRepository.findActiveByKey(walmart.getId(), "eggs", FakeClock.NOW).size());
      waitFor(
          () ->
              onFocusedView(withId(R.id.list_detail_recycler))
                  .check(
                      matches(
                          hasDescendant(
                              allOf(
                                  hasDescendant(itemTextMatcher("eggs")),
                                  hasDescendant(
                                      allOf(
                                          withId(R.id.item_aisle_chip),
                                          withText(R.string.no_aisle))))))));
    }
  }

  @Test
  public void notRightCorrectionSavesManualChipAndRefreshKeepsRejection() throws Exception {
    Store walmart = seedCacheCorrectionItems(false);
    String expectedChip =
        ApplicationProvider.getApplicationContext().getString(R.string.aisle_bay, "C12", "3");
    try (ActivityScenario<MainActivity> scenario = launchListDetail()) {
      waitForItemText("eggs");
      openCandidateMarkIncorrectDialog();

      onView(withId(R.id.dialog_aisle_input)).inRoot(isDialog()).perform(replaceText("C12"));
      onView(withId(R.id.dialog_bay_input)).inRoot(isDialog()).perform(replaceText("3"));
      onView(withText(R.string.mark_aisle_incorrect_confirm)).inRoot(isDialog()).perform(click());

      waitFor(() -> assertEquals("C12", itemRepository.getById(EGGS_ITEM_ID).getAisle()));
      waitFor(
          () ->
              onFocusedView(withId(R.id.list_detail_recycler))
                  .check(
                      matches(
                          hasDescendant(
                              allOf(
                                  hasDescendant(itemTextMatcher("eggs")),
                                  hasDescendant(
                                      allOf(withId(R.id.item_aisle_chip), withText(expectedChip))),
                                  hasDescendant(
                                      allOf(
                                          withId(R.id.item_lookup_source),
                                          withText(R.string.lookup_source_manual))))))));

      ListItem corrected = itemRepository.getById(EGGS_ITEM_ID);
      assertEquals("3", corrected.getBay());
      assertEquals(LookupStatus.FOUND, corrected.getLookupStatus());
      assertEquals(LookupSource.MANUAL, corrected.getLookupSource());
      assertEquals("eggs", corrected.getRawText());
      AisleCache cache = cacheRepository.find(walmart.getId(), "eggs");
      assertNotNull(cache);
      assertEquals("C12", cache.getAisle());
      assertEquals("3", cache.getBay());
      assertEquals(LookupSource.MANUAL, cache.getSource());
      assertEquals(FakeClock.NOW, cache.getFetchedAt());
      assertEquals(FakeClock.NOW + AisleCache.TTL_MILLIS, cache.getExpiresAt());
      List<RejectedAisleResult> rejections =
          rejectionRepository.findActiveByKey(walmart.getId(), "eggs", FakeClock.NOW);
      assertEquals(1, rejections.size());

      AisleLookupRepository.LookupOutcome outcome = lookupRepository.lookupItem(EGGS_ITEM_ID, true);
      assertEquals("C12", outcome.item.getAisle());
      assertEquals(LookupSource.MANUAL, outcome.item.getLookupSource());
      assertEquals(0, fakeStoreLookupService.getLookupCount());
    }
  }

  private Store seedCacheCorrectionItems(boolean includeMilk) {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Cache correction", null, false);
    Store walmart = storeRepository.findByBrand(StoreBrand.WALMART);
    cacheRepository.put(
        new AisleCache(
            "cache-eggs",
            walmart.getId(),
            "eggs",
            "A40",
            null,
            "Fake product",
            null,
            0.9f,
            LookupSource.CACHE,
            FakeClock.NOW,
            AisleCache.expiresAt(FakeClock.NOW)));
    StoreLookupResult.Found candidate =
        new StoreLookupResult.Found(
            "A40", null, "Fake product", null, 0.9f, LookupSource.WALMART_WEBVIEW);
    itemRepository.insert(
        ListItem.builder()
            .id(EGGS_ITEM_ID)
            .listId(list.getId())
            .storeId(walmart.getId())
            .rawText("eggs")
            .displayName("eggs")
            .normalizedText("eggs")
            .targetDate(date)
            .aisle("A40")
            .matchedProductName("Fake product")
            .matchConfidence(0.9f)
            .lookupStatus(LookupStatus.NEEDS_REVIEW)
            .lookupSource(LookupSource.CACHE)
            .matchCandidatesJson(LookupCandidatesCodec.encode(List.of(candidate)))
            .sortPosition(1)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build());
    if (includeMilk) {
      itemRepository.insert(
          ListItem.builder()
              .id("item-milk")
              .listId(list.getId())
              .storeId(walmart.getId())
              .rawText("milk")
              .displayName("milk")
              .normalizedText("milk")
              .targetDate(date)
              .aisle("A2")
              .matchedProductName("Milk")
              .matchConfidence(0.9f)
              .lookupStatus(LookupStatus.FOUND)
              .lookupSource(LookupSource.CACHE)
              .sortPosition(0)
              .createdAt(FakeClock.NOW)
              .updatedAt(FakeClock.NOW)
              .build());
    }
    return walmart;
  }

  private static ActivityScenario<MainActivity> launchListDetail() {
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent);
    waitFor(
        () ->
            onFocusedView(allOf(withId(R.id.list_row_name), withText("Cache correction")))
                .check(matches(isDisplayed())));
    onFocusedView(withId(R.id.lists_recycler))
        .perform(
            RecyclerViewActions.actionOnItem(
                hasDescendant(allOf(withId(R.id.list_row_name), withText("Cache correction"))),
                click()));
    waitFor(
        () ->
            onFocusedView(withId(R.id.list_detail_name))
                .check(matches(withText("Cache correction"))));
    return scenario;
  }

  private static void openCandidateMarkIncorrectDialog() {
    onFocusedView(withId(R.id.list_detail_recycler))
        .perform(
            RecyclerViewActions.actionOnItem(
                hasDescendant(itemTextMatcher("eggs")), clickChildViewWithId(R.id.item_not_right)));
    waitFor(
        () ->
            onView(withText(R.string.lookup_candidates_title))
                .inRoot(isDialog())
                .check(matches(isDisplayed())));
    waitFor(
        () ->
            onView(withText("Fake product (A40)"))
                .inRoot(isDialog())
                .check(matches(isDisplayed())));
    waitFor(
        () ->
            onView(withText(R.string.mark_aisle_incorrect))
                .inRoot(isDialog())
                .check(matches(isDisplayed())));
    onView(withText(R.string.mark_aisle_incorrect)).inRoot(isDialog()).perform(click());
    waitFor(
        () ->
            onView(withText(R.string.mark_aisle_incorrect_message))
                .inRoot(isDialog())
                .check(matches(isDisplayed())));
  }

  private static List<ListDetailRow> snapshotRows(ActivityScenario<MainActivity> scenario) {
    List<ListDetailRow> rows = new ArrayList<>();
    scenario.onActivity(activity -> appendAdapterRows(activity, rows));
    return rows;
  }

  private static void appendAdapterRows(MainActivity activity, List<ListDetailRow> rows) {
    RecyclerView recycler = activity.findViewById(R.id.list_detail_recycler);
    ListDetailAdapter adapter = (ListDetailAdapter) recycler.getAdapter();
    rows.addAll(adapter.getCurrentList());
  }

  private static int itemRowIndex(List<ListDetailRow> rows, String rawText) {
    for (int i = 0; i < rows.size(); i++) {
      if (rows.get(i) instanceof ListDetailRow.Item item
          && item.item().getRawText().equals(rawText)) {
        return i;
      }
    }
    return -1;
  }

  private static int attentionRowIndex(List<ListDetailRow> rows) {
    for (int i = 0; i < rows.size(); i++) {
      if (rows.get(i) instanceof ListDetailRow.AttentionHeader) {
        return i;
      }
    }
    return -1;
  }

  private static void scrollToPosition(int position) {
    onFocusedView(withId(R.id.list_detail_recycler))
        .perform(RecyclerViewActions.scrollToPosition(position));
  }

  private static void clickItemCheckbox(String itemText) {
    waitForItemText(itemText);
    onFocusedView(withId(R.id.list_detail_recycler))
        .perform(
            RecyclerViewActions.actionOnItem(
                hasDescendant(itemTextMatcher(itemText)),
                clickChildViewWithId(R.id.item_checkbox)));
  }

  private static void checkItemCheckbox(String itemText, boolean checked) {
    waitForItemText(itemText);
    onFocusedView(withId(R.id.list_detail_recycler))
        .perform(RecyclerViewActions.scrollTo(hasDescendant(itemTextMatcher(itemText))));
    onFocusedView(withId(R.id.list_detail_recycler))
        .check(
            matches(
                hasDescendant(
                    allOf(
                        hasDescendant(itemTextMatcher(itemText)),
                        hasDescendant(
                            allOf(
                                withId(R.id.item_checkbox),
                                checked ? isChecked() : Matchers.not(isChecked())))))));
  }

  private static ViewAction clickChildViewWithId(int viewId) {
    return new ViewAction() {
      @Override
      public Matcher<View> getConstraints() {
        return isDisplayed();
      }

      @Override
      public String getDescription() {
        return "click child view with id " + viewId;
      }

      @Override
      public void perform(UiController uiController, View view) {
        View child = view.findViewById(viewId);
        if (child == null) {
          throw new AssertionError("No child view with id " + viewId);
        }
        child.performClick();
        uiController.loopMainThreadUntilIdle();
      }
    };
  }

  private static ViewInteraction onFocusedView(Matcher<View> matcher) {
    return onView(allOf(matcher, inFocusedWindow()));
  }

  private static Matcher<View> inFocusedWindow() {
    return new TypeSafeMatcher<>() {
      @Override
      protected boolean matchesSafely(View view) {
        return view.hasWindowFocus();
      }

      @Override
      public void describeTo(Description description) {
        description.appendText("view is in the focused window");
      }
    };
  }

  private static ViewAction clickAddItemButton() {
    return new ViewAction() {
      @Override
      public Matcher<View> getConstraints() {
        return isAssignableFrom(EditText.class);
      }

      @Override
      public String getDescription() {
        return "click the add item button of the same row";
      }

      @Override
      public void perform(UiController uiController, View view) {
        View ancestor = view;
        while (ancestor.getParent() instanceof View) {
          ancestor = (View) ancestor.getParent();
          View button = ancestor.findViewById(R.id.add_item_button);
          if (button != null) {
            button.performClick();
            uiController.loopMainThreadUntilIdle();
            return;
          }
        }
        throw new AssertionError("add item row has no add_item_button");
      }
    };
  }

  private static void waitForText(String text) {
    waitFor(() -> onFocusedView(withText(text)).check(matches(isDisplayed())));
  }

  private static void waitForText(int textRes) {
    waitFor(() -> onFocusedView(withText(textRes)).check(matches(isDisplayed())));
  }

  /** Matches the raw text of a list item row, ignoring the hidden display name field. */
  private static Matcher<View> itemTextMatcher(String text) {
    return allOf(withId(R.id.item_raw_text), withText(text));
  }

  private static void waitForItemText(String text) {
    waitFor(() -> onFocusedView(itemTextMatcher(text)).check(matches(isDisplayed())));
  }

  private static void waitForContentDescription(String description) {
    waitFor(() -> onFocusedView(withContentDescription(description)).check(matches(isDisplayed())));
  }

  private static void waitForBranchPicker() {
    waitFor(
        () -> onFocusedView(withText(R.string.branch_picker_title)).check(matches(isDisplayed())));
  }

  private static NearbyStore branch(StoreBrand brand) {
    return new NearbyStore(
        "branch-" + brand.name(),
        brand,
        brand.getDisplayName() + " #123",
        "1 Main St",
        "Denver",
        "CO",
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  private static void waitFor(Runnable assertion) {
    TestWait.waitFor(assertion);
  }

  @Module
  @InstallIn(SingletonComponent.class)
  static final class FakeLookupModule {

    private FakeLookupModule() {}

    @Provides
    @Singleton
    static FakeStoreLookupService provideFakeWalmartLookupService() {
      return new FakeStoreLookupService(StoreBrand.WALMART);
    }

    @Provides
    @Singleton
    @IntoSet
    static StoreLookupService provideWalmartLookupService(FakeStoreLookupService service) {
      return service;
    }
  }
}
