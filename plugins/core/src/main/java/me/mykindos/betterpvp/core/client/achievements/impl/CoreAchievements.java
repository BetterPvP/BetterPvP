package me.mykindos.betterpvp.core.client.achievements.impl;

import jakarta.inject.Qualifier;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Marks the sets of core's achievements and achievement loaders, so another feature cannot add to them by accident. */
@Qualifier
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface CoreAchievements {
}
