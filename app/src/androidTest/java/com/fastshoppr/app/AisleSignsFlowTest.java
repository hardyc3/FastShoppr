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
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import java.util.List;
import javax.inject.Inject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class AisleSignsFlowTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject AisleSignRepository signRepository;
  @Inject StoreRepository storeRepository;
  @Inject IdGenerator idGenerator;
  @Inject Clock clock;

  private Store store;

  @Before
  public void setUp() {
    hiltRule.inject();
    store = storeRepository.findByBrand(StoreBrand.WALMART);
    signRepository.deleteByStore(store.getId());
    AisleSign sign =
        new AisleSign(
            idGenerator.newId(),
            store.getId(),
            "Aisle 12 Dairy eggs",
            List.of("dairy", "eggs"),
            "12",
            "3",
            0.9f,
            clock.nowMillis(),
            clock.nowMillis(),
            null);
    signRepository.save(sign);
  }

  @After
  public void tearDown() {
    signRepository.deleteByStore(store.getId());
  }

  @Test
  public void savedSignsCanBeEditedAndSoftDeletedFromStoreSettings() {
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
      openSignList();
      TestWait.waitFor(
          () -> onView(withText("Aisle 12 · Bay 3")).check(matches(isDisplayed())), 10_000L);

      onView(withId(R.id.btnEditSign)).perform(click());
      onView(withId(R.id.inputAisle)).perform(replaceText("13"), closeSoftKeyboard());
      onView(withText(R.string.save)).perform(click());

      TestWait.waitFor(
          () -> onView(withText("Aisle 13 · Bay 3")).check(matches(isDisplayed())), 10_000L);
      onView(withId(R.id.btnDeleteSign)).perform(click());
      onView(withText(R.string.aisle_sign_delete)).perform(click());

      TestWait.waitFor(
          () -> onView(withText(R.string.aisle_sign_empty)).check(matches(isDisplayed())), 10_000L);
    }
  }

  @Test
  public void cameraCaptureScreenExplainsPermissionAndManualAisleFallback() {
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
      openSignList();
      onView(withId(R.id.btnCaptureSign)).perform(click());
      onView(withText(R.string.aisle_sign_camera_permission_message)).check(matches(isDisplayed()));
      onView(withText(R.string.aisle_sign_manual_entry_available)).check(matches(isDisplayed()));
      onView(withId(R.id.btnAllowCamera)).check(matches(isDisplayed()));
    }
  }

  private static void openSignList() {
    onView(withId(R.id.open_settings_button)).perform(click());
    TestWait.waitFor(
        () -> onView(withText("Aisle signs · Walmart")).check(matches(isDisplayed())), 10_000L);
    onView(withText("Aisle signs · Walmart")).perform(click());
  }
}
