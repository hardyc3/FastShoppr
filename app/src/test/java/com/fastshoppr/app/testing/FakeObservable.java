/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.testing;

import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.observation.Registration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Test observable that replays the latest value to new subscribers. */
public final class FakeObservable<T> implements Observable<T> {

  private final List<Consumer<T>> consumers = new ArrayList<>();
  private T value;
  private boolean hasValue;

  @Override
  public Registration subscribe(Consumer<T> observer) {
    consumers.add(observer);
    if (hasValue) {
      observer.accept(value);
    }
    return () -> consumers.remove(observer);
  }

  public void emit(T next) {
    value = next;
    hasValue = true;
    for (Consumer<T> consumer : List.copyOf(consumers)) {
      consumer.accept(next);
    }
  }

  public int subscriberCount() {
    return consumers.size();
  }
}
