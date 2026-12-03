package me.mykindos.betterpvp.champions.champions.skills.tags;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Tags a skill has on top of those its marker interfaces give, for categories with no marker, such as
 * {@link SkillTag#PROJECTILE} and {@link SkillTag#MELEE}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface SkillTags {

    SkillTag[] value();
}
