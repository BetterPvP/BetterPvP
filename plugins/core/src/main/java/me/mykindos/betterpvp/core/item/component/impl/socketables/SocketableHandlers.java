package me.mykindos.betterpvp.core.item.component.impl.socketables;

import jakarta.inject.Qualifier;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Marks the set of listeners that make runes and gems work, so it is not mistaken for any other set of listeners. */
@Qualifier
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface SocketableHandlers {
}
