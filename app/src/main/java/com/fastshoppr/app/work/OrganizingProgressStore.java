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
package com.fastshoppr.app.work;

import androidx.annotation.Nullable;
import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.observation.Registration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;

/** In-process progress for active organizing runs (UI-only, non-sensitive). */
@Singleton
public final class OrganizingProgressStore {

  private final Map<String, OrganizingProgress> map = new LinkedHashMap<>();
  private final CopyOnWriteArrayList<Subscription> subscriptions = new CopyOnWriteArrayList<>();
  private final AtomicBoolean suppressCompletion = new AtomicBoolean(false);

  @Inject
  public OrganizingProgressStore() {}

  public Observable<OrganizingProgress> observe(String listId) {
    return observer -> subscribe(listId, observer);
  }

  private Registration subscribe(String listId, Consumer<OrganizingProgress> observer) {
    Subscription subscription = new Subscription(listId, observer);
    subscriptions.add(subscription);
    observer.accept(current(listId));
    return () -> subscriptions.remove(subscription);
  }

  /**
   * Set while "Delete all data" tears down in-flight runs. The lookup service reads this before
   * posting any completion notification so no stale organizing state appears after a reset.
   */
  public void setSuppressCompletion(boolean suppress) {
    suppressCompletion.set(suppress);
  }

  public boolean shouldSuppressCompletion() {
    return suppressCompletion.get();
  }

  @Nullable
  public synchronized OrganizingProgress get(String listId) {
    return map.get(listId);
  }

  public synchronized void update(OrganizingProgress progress) {
    if (progress == null || progress.listId == null) {
      return;
    }
    map.put(progress.listId, progress);
    notifySubscribers(progress.listId);
  }

  public synchronized void clear(String listId) {
    if (listId == null) {
      return;
    }
    map.remove(listId);
    notifySubscribers(listId);
  }

  public synchronized void clearAll() {
    map.clear();
    for (String listId : ListIds.of(subscriptions)) {
      notifySubscribers(listId);
    }
  }

  @Nullable
  private synchronized OrganizingProgress current(String listId) {
    return listId == null ? null : map.get(listId);
  }

  private void notifySubscribers(String listId) {
    OrganizingProgress value = map.get(listId);
    for (Subscription subscription : subscriptions) {
      if (subscription.listId.equals(listId)) {
        subscription.observer.accept(value);
      }
    }
  }

  private record Subscription(String listId, Consumer<OrganizingProgress> observer) {}

  private static final class ListIds {
    private static Set<String> of(CopyOnWriteArrayList<Subscription> subscriptions) {
      Set<String> ids = new LinkedHashSet<>();
      for (Subscription subscription : subscriptions) {
        ids.add(subscription.listId);
      }
      return ids;
    }

    private ListIds() {}
  }
}
