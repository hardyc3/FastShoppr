/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.data.preferences;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SettingsPreferencesAisleSignTest {

  private SettingsPreferences settings;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    SharedPreferences preferences =
        context.getSharedPreferences(
            "aisle-sign-settings-" + System.nanoTime(), Context.MODE_PRIVATE);
    preferences.edit().clear().commit();
    settings = new SettingsPreferences(preferences);
  }

  @Test
  public void signLookupDefaultsOnAndAiDefaultsOff() {
    assertTrue(settings.isSignLookupEnabled());
    assertFalse(settings.isAisleSignAiEnabled());
  }

  @Test
  public void persistsBothTogglesAndClearsThemWithSettings() {
    settings.setSignLookupEnabled(false);
    settings.setAisleSignAiEnabled(true);

    assertFalse(settings.isSignLookupEnabled());
    assertTrue(settings.isAisleSignAiEnabled());

    settings.clearAll();

    assertTrue(settings.isSignLookupEnabled());
    assertFalse(settings.isAisleSignAiEnabled());
  }
}
