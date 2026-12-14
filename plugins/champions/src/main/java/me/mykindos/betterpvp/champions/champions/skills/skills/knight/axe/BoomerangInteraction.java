package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.BoomerangAxeProjectile;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Boomerang (CLANS-220), the skill-specific override of Magnetic Axe: the axe flies out to full range and comes
 * back, hitting each enemy once on the way out and once on the way back, each hit at {@code damage} of the axe's
 * damage ({@link BoomerangAxeProjectile}).
 * <p>
 * The throw, the placeholder in the hotbar and handing the axe back stay Magnetic Axe's: the axe goes into that
 * skill's flight list, so its guards (quit, death, teleport, inventory) cover it as they do any thrown axe.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Magnetic Axe is Magnetic Axe.
 */
public class BoomerangInteraction extends SkillInteraction<MagneticAxe> {

    private final MagneticAxeInteraction axe;
    @Getter
    private final double damageMultiplier;

    @AssistedInject
    public BoomerangInteraction(@Assisted @NotNull MagneticAxeInteraction axe, @NotNull SkillLevelService levels,
                                @NotNull SkillCosts costs, @Assisted double damageMultiplier) {
        super(axe.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.axe = axe;
        this.damageMultiplier = damageMultiplier;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull BoomerangInteraction create(@NotNull MagneticAxeInteraction axe, double damageMultiplier);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return axe.throwAxe(player, level, (caster, hitbox, location, alive, item, slot, damage, speed, skill,
                                            processor) -> new BoomerangAxeProjectile(caster, hitbox, location, alive,
                item, slot, damage, speed, skill, processor, damageMultiplier));
    }
}
