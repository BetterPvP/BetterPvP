package me.mykindos.betterpvp.game.framework.match;

import jakarta.inject.Scope;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * One instance per match. A match's objects go when the match ends, and the next match gets new ones.
 */
@Scope
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface MatchScope {
}
