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
import static androidx.test.espresso.action.ViewActions.replaceText;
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
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;

import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import javax.inject.Inject;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class LookupFlowTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject FastShopprDatabase database;
  @Inject SelectedStoreRepository selectedStoreRepository;

  @Before
  public void setUp() {
    hiltRule.inject();
    clearData();
    for (StoreBrand brand : StoreBrand.values()) {
      if (brand != StoreBrand.CUSTOM) {
        selectedStoreRepository.clear(brand);
      }
    }
    selectedStoreRepository.select(branch(StoreBrand.WALMART));
  }

  @After
  public void tearDown() {
    clearData();
    for (StoreBrand brand : StoreBrand.values()) {
      if (brand != StoreBrand.CUSTOM) {
        selectedStoreRepository.clear(brand);
      }
    }
  }

  private void clearData() {
    SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
    try {
      sqlite.execSQL("DELETE FROM list_items");
      sqlite.execSQL("DELETE FROM shopping_lists");
      sqlite.execSQL("DELETE FROM capture_sessions");
      sqlite.execSQL("DELETE FROM stores WHERE isCustom = 1");
    } finally {
      try {
        sqlite.close();
      } catch (java.io.IOException ignored) {
      }
    }
  }

  @Test
  public void listDetailAddItemAndToggleChecked() {
    Intent intent =
        new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
      waitFor(
          () -> focusedView(withText(R.string.lists_empty_title)).check(matches(isDisplayed())));
      focusedView(withId(R.id.create_list_button)).perform(click());
      focusedView(withText(android.R.string.ok)).perform(click());
      waitFor(() -> focusedView(withId(R.id.list_detail_name)).check(matches(isDisplayed())));

      focusedView(withId(R.id.add_store_button)).perform(click());
      focusedView(withId(R.id.store_spinner)).inRoot(isDialog()).perform(click());
      focusedView(withText("Walmart")).inRoot(isPlatformPopup()).perform(click());
      focusedView(withText(R.string.add_store_add)).inRoot(isDialog()).perform(click());

      waitForContentDescription("Add item to Walmart");
      focusedView(withContentDescription(containsString("Add item to Walmart")))
          .perform(replaceText("milk"), clickAddItemButton());
      waitForText("milk");

      clickItemCheckbox("milk");
      checkItemCheckbox("milk", true);

      focusedView(withId(R.id.list_detail_recycler))
          .perform(
              androidx.test.espresso.contrib.RecyclerViewActions.actionOnItem(
                  hasDescendant(itemTextMatcher("milk")),
                  clickChildViewWithId(R.id.item_overflow)));
      focusedView(withText(R.string.set_aisle)).perform(click());
      focusedView(withId(R.id.dialog_aisle_input)).perform(replaceText("A12"));
      focusedView(withText(R.string.save)).perform(click());
      waitForText("Aisle A12");
    }
  }

  private static NearbyStore branch(StoreBrand brand) {
    return new NearbyStore(
        "branch-" + brand.name(),
        brand,
        label(brand) + " #123",
        "1 Main St",
        "Denver",
        "CO",
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  private static ViewInteraction focusedView(Matcher<View> matcher) {
    return onView(allOf(matcher, inFocusedWindow()));
  }

  private static Matcher<View> inFocusedWindow() {
    return new TypeSafeMatcher<View>() {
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

  private static void waitForContentDescription(String description) {
    waitFor(
        () ->
            focusedView(withContentDescription(containsString(description)))
                .check(matches(isDisplayed())));
  }

  private static void waitForText(String text) {
    waitFor(() -> focusedView(allOf(withText(text), isDisplayed())).check(matches(isDisplayed())));
  }

  private static void clickItemCheckbox(String itemText) {
    waitForItemText(itemText);
    focusedView(withId(R.id.list_detail_recycler))
        .perform(
            RecyclerViewActions.actionOnItem(
                hasDescendant(itemTextMatcher(itemText)),
                clickChildViewWithId(R.id.item_checkbox)));
  }

  private static void checkItemCheckbox(String itemText, boolean checked) {
    waitForItemText(itemText);
    focusedView(withId(R.id.list_detail_recycler))
        .perform(RecyclerViewActions.scrollTo(hasDescendant(itemTextMatcher(itemText))));
    focusedView(withId(R.id.list_detail_recycler))
        .check(
            matches(
                hasDescendant(
                    allOf(
                        hasDescendant(itemTextMatcher(itemText)),
                        hasDescendant(
                            allOf(
                                withId(R.id.item_checkbox),
                                checked
                                    ? isChecked()
                                    : org.hamcrest.Matchers.not(isChecked())))))));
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

  private static Matcher<View> itemTextMatcher(String text) {
    return allOf(withId(R.id.item_raw_text), withText(text));
  }

  private static void waitForItemText(String text) {
    waitFor(() -> focusedView(itemTextMatcher(text)).check(matches(isDisplayed())));
  }

  private static void waitFor(Runnable assertion) {
    TestWait.waitFor(assertion);
  }
}
