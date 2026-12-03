package me.mykindos.betterpvp.core.components.champions;

import net.kyori.adventure.text.format.NamedTextColor;

/**
 * What a Champions skill is about, read through {@link IChampionsSkill#getSkillTags()}. Augments target skills by
 * tag, for example Multishot needs {@link #PROJECTILE}, and effects such as Rooted and Frenzy act on
 * {@link #MOVEMENT} skills.
 * <p>
 * Champions names a skill's tags on its class. How a skill is used (charged, channelled, toggled, on a cooldown) is
 * not a tag: its skill type already says that. Lore lists a skill's tags in the order they are declared here.
 */
public enum SkillTag {

    /** Launches something that travels and hits: an arrow, a thrown item, an orb. */
    PROJECTILE("projectile", NamedTextColor.DARK_AQUA),
    /** Delivered through the player's melee hits, or a strike at melee range. */
    MELEE("melee", NamedTextColor.DARK_GREEN),
    CROWD_CONTROL("crowd-control", NamedTextColor.GOLD),
    DAMAGE("damage", NamedTextColor.DARK_RED),
    /** Moves the player. Rooted players can't use these, and Frenzy affects them. */
    MOVEMENT("movement", NamedTextColor.WHITE),
    /** Affects an area rather than one target. */
    AREA("aoe", NamedTextColor.GOLD),
    BUFF("buff", NamedTextColor.GREEN),
    DEBUFF("debuff", NamedTextColor.RED),
    OFFENSIVE("offensive", NamedTextColor.LIGHT_PURPLE),
    DEFENSIVE("defensive", NamedTextColor.GRAY),
    HEALTH("health", NamedTextColor.RED),
    FIRE("fire", NamedTextColor.YELLOW),
    TEAM("team", NamedTextColor.AQUA),
    WORLD("world", NamedTextColor.DARK_PURPLE),
    UTILITY("utility", NamedTextColor.LIGHT_PURPLE);

    private final String loreKey;
    private final NamedTextColor color;

    SkillTag(String loreKey, NamedTextColor color) {
        this.loreKey = loreKey;
        this.color = color;
    }

    /**
     * @return the translation key of this tag's lore label
     */
    public String getTranslationKey() {
        return "champions.skill.tag." + loreKey;
    }

    public NamedTextColor getColor() {
        return color;
    }
}
