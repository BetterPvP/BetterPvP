package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Qualifier;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Marks the set of core's items, so a feature in another package cannot add to it by accident. */
@Qualifier
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface CoreItems {
}
