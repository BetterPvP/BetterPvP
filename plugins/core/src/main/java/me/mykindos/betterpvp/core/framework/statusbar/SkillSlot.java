package me.mykindos.betterpvp.core.framework.statusbar;

import lombok.Value;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

/**
 * One skill slot beside the hotbar: what it shows, and how much of its cooldown is left, from 0 (ready) to 1.
 */
@Value
public class SkillSlot {

    private static final char EMPTY = '\uE070';

    Component icon;
    double cooldown;

    /** A slot with no skill, which shows the greyed out sign of its type. */
    public static SkillSlot empty(SkillType type) {
        return new SkillSlot(Component.text(emptySign(type)), 0);
    }

    /**
     * A slot with a skill. The pack names each icon in its language file, so a new icon needs no code here. A skill the
     * pack has no icon for shows the sign of its type.
     *
     * @param icon the skill's icon texture, of which only the file name counts
     */
    public static SkillSlot of(SkillType type, Key icon, double cooldown) {
        final String name = icon.value().substring(icon.value().lastIndexOf('/') + 1);
        return new SkillSlot(Component.translatable("hud.skill." + name, String.valueOf(emptySign(type))), cooldown);
    }

    // The pack draws the signs in the order of the slots in SkillType.
    private static char emptySign(SkillType type) {
        return (char) (EMPTY + type.ordinal());
    }
}
