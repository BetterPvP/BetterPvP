package me.mykindos.betterpvp.champions.item.augment;

/**
 * Which items accept an Augment Crystal and which skills it affects. See {@code docs/SKILL_AUGMENTS.md}.
 */
public enum AugmentTarget {

    /** Swords, for the equipped sword skill. */
    SWORD,
    /** Axes, for the equipped axe skill. */
    AXE,
    /** Bows and crossbows, for the equipped bow skill. */
    BOW,
    /** Any skill weapon, for the equipped skill of that weapon's type. */
    ACTIVE,
    /** Any armour piece, for both equipped passives. */
    PASSIVE,
    /** Any skill weapon or armour piece: as {@link #ACTIVE} on a weapon, as {@link #PASSIVE} on armour. */
    ANY,
    /** One named skill, on an item that can use it. */
    SKILL
}
