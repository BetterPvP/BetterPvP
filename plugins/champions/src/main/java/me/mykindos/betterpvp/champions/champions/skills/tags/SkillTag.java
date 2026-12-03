package me.mykindos.betterpvp.champions.champions.skills.tags;

import me.mykindos.betterpvp.champions.champions.skills.types.AreaOfEffectSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.BuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DefensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.FireSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.MovementSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.TeamSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.UtilitySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.WorldSkill;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A category a skill belongs to. Augments target skills by tag, for example Multishot needs {@link #PROJECTILE}.
 * <p>
 * Most tags follow from the skill's marker interfaces in {@code skills/types}. The rest, such as {@link #PROJECTILE}
 * and {@link #MELEE}, are given explicitly with {@link SkillTags} on the skill class. Lore lists a skill's tags in
 * the order they are declared here.
 */
public enum SkillTag {

    /** Held to charge, then released. */
    CHARGE("charge", NamedTextColor.AQUA, ChargeSkill.class::isInstance),
    /** Prepares the next arrow the player shoots. */
    ARROW("arrow", NamedTextColor.DARK_BLUE, PrepareArrowSkill.class::isInstance),
    /** Costs energy to use or to keep up. */
    ENERGY("energy", NamedTextColor.YELLOW, skill -> skill instanceof EnergySkill || skill instanceof EnergyChannelSkill),
    /** Switched on and off. */
    TOGGLE("toggle", NamedTextColor.GRAY, ToggleSkill.class::isInstance),
    /** Held for as long as it runs. Charge skills are {@link #CHARGE}, not channels. */
    CHANNEL("channel", NamedTextColor.BLUE, skill -> skill instanceof ChannelSkill && !(skill instanceof ChargeSkill)),
    /** Launches something that travels and hits: an arrow, a thrown item, an orb. */
    PROJECTILE("projectile", NamedTextColor.DARK_AQUA, PrepareArrowSkill.class::isInstance),
    /** Delivered through the player's melee hits, or a strike at melee range. */
    MELEE("melee", NamedTextColor.DARK_GREEN, null),
    CROWD_CONTROL("crowd-control", NamedTextColor.GOLD, CrowdControlSkill.class::isInstance),
    DAMAGE("damage", NamedTextColor.DARK_RED, DamageSkill.class::isInstance),
    MOVEMENT("movement", NamedTextColor.WHITE, MovementSkill.class::isInstance),
    /** Affects an area rather than one target. */
    AREA("aoe", NamedTextColor.GOLD, AreaOfEffectSkill.class::isInstance),
    BUFF("buff", NamedTextColor.GREEN, BuffSkill.class::isInstance),
    DEBUFF("debuff", NamedTextColor.RED, DebuffSkill.class::isInstance),
    OFFENSIVE("offensive", NamedTextColor.LIGHT_PURPLE, OffensiveSkill.class::isInstance),
    DEFENSIVE("defensive", NamedTextColor.GRAY, DefensiveSkill.class::isInstance),
    HEALTH("health", NamedTextColor.RED, HealthSkill.class::isInstance),
    FIRE("fire", NamedTextColor.YELLOW, FireSkill.class::isInstance),
    TEAM("team", NamedTextColor.AQUA, TeamSkill.class::isInstance),
    WORLD("world", NamedTextColor.DARK_PURPLE, WorldSkill.class::isInstance),
    UTILITY("utility", NamedTextColor.LIGHT_PURPLE, UtilitySkill.class::isInstance),
    /** Has a cooldown. Not shown in lore, which already shows the cooldown. */
    COOLDOWN(null, NamedTextColor.WHITE, CooldownSkill.class::isInstance);

    private final @Nullable String loreKey;
    private final NamedTextColor color;
    private final @Nullable Predicate<Object> marker;

    SkillTag(@Nullable String loreKey, NamedTextColor color, @Nullable Predicate<Object> marker) {
        this.loreKey = loreKey;
        this.color = color;
        this.marker = marker;
    }

    /**
     * @return the translation key of this tag's lore label, or null if it is not shown in lore
     */
    public @Nullable String getTranslationKey() {
        return loreKey == null ? null : "champions.skill.tag." + loreKey;
    }

    public NamedTextColor getColor() {
        return color;
    }

    /**
     * The tags a skill has: those its marker interfaces give, plus those its class names with {@link SkillTags}.
     *
     * @param skill the skill
     * @return a new, modifiable set of its tags
     */
    public static EnumSet<SkillTag> of(Object skill) {
        final EnumSet<SkillTag> tags = EnumSet.noneOf(SkillTag.class);
        for (SkillTag tag : values()) {
            if (tag.marker != null && tag.marker.test(skill)) {
                tags.add(tag);
            }
        }
        final SkillTags explicit = skill.getClass().getAnnotation(SkillTags.class);
        if (explicit != null) {
            tags.addAll(Set.of(explicit.value()));
        }
        return tags;
    }
}
