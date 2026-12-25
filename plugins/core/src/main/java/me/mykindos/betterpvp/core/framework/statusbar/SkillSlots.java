package me.mykindos.betterpvp.core.framework.statusbar;

import lombok.Value;

import java.util.List;

/**
 * The skill slots beside the hotbar, each side from left to right. A side holds no slots, two or three, which are the
 * widths the pack draws.
 */
@Value
public class SkillSlots {

    public static final SkillSlots NONE = new SkillSlots(List.of(), List.of());

    List<SkillSlot> left;
    List<SkillSlot> right;
}
