package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Toggles a {@link MageToggle} on dropping a weapon, and runs it every tick while it is on.
 * <p>
 * Dropping turns it on, paying its start cost (without the energy it stays on but says nothing, then the first tick
 * it can't pay turns it off, as before), or off. {@code SkillListener} used to run {@code process} every tick and turn
 * it off when the use gates refused it; the tick here is a background interaction that does the same. Being silenced,
 * levitated, stunned or in water turns it off with the reason, checked on the tick rather than when the effect lands.
 *
 * @param <S> the toggle
 */
public abstract class MageToggleInteraction<S extends MageToggle> extends SkillInteraction<S> {

    protected final EnergyService energy;
    protected final EffectManager effects;
    private final List<SkillInteraction<S>> background = new ArrayList<>();

    protected MageToggleInteraction(@NotNull S skill, @NotNull SkillLevelService levels, @NotNull SkillCosts costs,
                                    @NotNull EnergyService energy, @NotNull EffectManager effects,
                                    @NotNull ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.energy = energy;
        this.effects = effects;
        this.background.add(new Tick());
        addStartCondition(drops.weaponDropped());
    }

    /** Adds an interaction that runs beside the toggle, such as a hit while it is on. */
    protected final void addBackground(@NotNull SkillInteraction<S> interaction) {
        background.add(interaction);
    }

    @Override
    public @NotNull List<SkillInteraction<S>> getBackground() {
        return background;
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (skill.isActive(player)) {
            skill.cancel(player, null);
            return InteractionResult.Success.ADVANCE;
        }
        skill.turnOn(player);
        final float startCost = (float) skill.stat(player, SkillStat.ENERGY, skill.getEnergyStartCost(level));
        if (energy.use(player, skill.getName(), startCost, false)) {
            skill.sendOn(player);
        } else {
            skill.cancel(player, null);
        }
        player.updateInventory();
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * One tick of the toggle while it is on.
     *
     * @return whether it stays on
     */
    protected abstract boolean process(@NotNull Player player, int level);

    /**
     * @return the reason the toggle turns off this tick before it runs, or null if it may run; an empty reason turns
     * it off without one
     */
    @Nullable String interrupted(@NotNull Player player) {
        if (UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
            return "";
        }
        if (!skill.canUseInLiquid() && Footing.isInWater(player)) {
            return "Water";
        }
        if (!skill.canUseWhileSilenced() && effects.hasEffect(player, EffectTypes.SILENCE)) {
            return "Silenced";
        }
        if (!skill.canUseWhileLevitating() && effects.hasEffect(player, EffectTypes.LEVITATION)) {
            return "Levitating";
        }
        if (!skill.canUseWhileStunned() && effects.hasEffect(player, EffectTypes.STUN)) {
            return "Stunned";
        }
        return null;
    }

    /** Runs the toggle every tick while it is on. */
    private final class Tick extends SkillInteraction<S> {

        private Tick() {
            super(MageToggleInteraction.this.skill, InteractionInputs.TICK,
                    MageToggleInteraction.this.levels, MageToggleInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            if (!skill.isActive(player)) {
                return InteractionResult.Success.ADVANCE;
            }
            final String reason = interrupted(player);
            if (reason != null) {
                skill.cancel(player, reason.isEmpty() ? null : reason);
            } else if (!process(player, level)) {
                skill.cancel(player, null);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
