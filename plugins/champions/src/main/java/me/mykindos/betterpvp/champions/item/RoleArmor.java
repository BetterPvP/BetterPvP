package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Qualifier;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Marks the set of role armour {@link ArmorModule} binds, so another item set cannot add to it by accident. */
@Qualifier
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface RoleArmor {
}
