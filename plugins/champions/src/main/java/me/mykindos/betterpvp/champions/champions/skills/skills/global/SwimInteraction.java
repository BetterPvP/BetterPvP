package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Swim: toggling sneak in water pushes the player the way they look, for energy, at most once per internal cooldown.
 * The listener ran on every sneak toggle, pressing and letting go alike, so this has a root on each.
 * <p>
 * Swim is not a weapon skill and fires no use event, as before: it checks silence, its internal cooldown and its
 * energy itself. Unlike the listener, a player without Swim is no longer told it is silenced when they sneak in water.
 */
@Singleton
public class SwimInteraction extends SkillInteraction<Swim> {

    private final CooldownManager cooldowns;
    private final EnergyService energy;
    private final EffectManager effects;

    @Inject
    SwimInteraction(Swim skill, SkillLevelService levels, SkillCosts costs, CooldownManager cooldowns,
                    EnergyService energy, EffectManager effects) {
        super(skill, InteractionInputs.SNEAK_START, levels, costs);
        this.cooldowns = cooldowns;
        this.energy = energy;
        this.effects = effects;
    }

    @Override
    public @NotNull List<InteractionChainNode> createNodes() {
        return List.of(createNode(),
                new InteractionChainNode(InteractionInputs.SNEAK_END, this, Timing.ZERO, Timing.ZERO, InputCount.ONE));
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        swim(player, level);
        return InteractionResult.Success.ADVANCE;
    }

    void swim(Player player, int level) {
        if (!Footing.isInLiquid(player)) {
            return;
        }

        if (effects.hasEffect(player, EffectTypes.SILENCE)) {
            UtilMessage.message(player, skill.getName(), "champions.skill.global.swim.silenced");
            return;
        }

        if (cooldowns.use(player, skill.getName(), skill.getInternalCooldown(), false)
                && energy.use(player, skill.getName(), skill.getEnergy(player, level), true)) {
            VelocityData velocityData = new VelocityData(player.getLocation().getDirection(), 0.6D, false, 0.0, 0.2D, 0.6D, false);
            UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GENERIC_SPLASH, 0.3F, 2.0F);
        }
    }
}
