package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;

/**
 * Permafrost (CLANS-303), the skill-specific override of Arctic Armour: the Slowness its field gives enemies the mage
 * hits is {@code levels} (1) higher than the skill's own. Everything else, its resistance for allies, frozen water,
 * energy and toggle, is Arctic Armour's.
 * <p>
 * Only the player with the crystal in their armour gets this; everyone else's Arctic Armour is Arctic Armour.
 */
public class PermafrostInteraction extends ArcticArmourInteraction {

    @Getter
    private final int extraLevels;

    public PermafrostInteraction(@NotNull ArcticArmourInteraction arcticArmour, int extraLevels) {
        super(arcticArmour);
        this.extraLevels = extraLevels;
    }

    @Override
    protected int slownessStrength() {
        return super.slownessStrength() + extraLevels;
    }
}
