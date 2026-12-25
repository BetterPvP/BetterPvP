package me.mykindos.betterpvp.core.framework.statusbar;

import lombok.Builder;
import lombok.Value;

/**
 * What the status bar shows at one moment.
 */
@Value
@Builder
class StatusBarView {

    /** Current health, with bonus health counted in. */
    double health;
    double maxHealth;
    double bonusHealth;
    /** The share of the bar the health filled before the last hit, from 0 to 1. */
    double trail;
    HealthBarPalette palette;

    /** Current mana, which goes past {@code maxMana} while a boost is left. */
    double mana;
    double maxMana;

    SkillSlots skills;
}
