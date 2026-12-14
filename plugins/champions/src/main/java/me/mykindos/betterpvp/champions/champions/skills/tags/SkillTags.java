package me.mykindos.betterpvp.champions.champions.skills.tags;

import me.mykindos.betterpvp.core.components.champions.SkillTag;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The tags a skill has on top of those its skill type gives, such as {@link SkillTag#PROJECTILE},
 * {@link SkillTag#MOVEMENT} or {@link SkillTag#DAMAGE}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface SkillTags {

    SkillTag[] value();
}
