package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Hemorrhage (CLANS-304), the skill-specific override of Leech: preparing it is Leech's, and the prepared hit tethers
 * the target and the enemies near it as Leech does. Then every enemy the tether reached from the target chains on to
 * the nearest enemy within {@code range} of it that isn't tethered yet, so the tether runs one link further. The extra
 * links drain and heal like any other and break the same way.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Leech is Leech.
 */
public class HemorrhageInteraction extends WrappingSkillInteraction<Leech> {

    /** How far each enemy the tether reached chains on to one more. */
    @Getter
    private final double hopRange;
    private final List<SkillInteraction<Leech>> background;

    public HemorrhageInteraction(@NotNull LeechInteraction leech, double hopRange) {
        super(leech);
        this.hopRange = hopRange;
        this.background = List.of(leech.hemorrhageHit(hopRange));
    }

    @Override
    public @NotNull List<SkillInteraction<Leech>> getBackground() {
        return background;
    }
}
