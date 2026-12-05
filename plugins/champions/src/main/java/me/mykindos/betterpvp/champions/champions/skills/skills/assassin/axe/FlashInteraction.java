package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.charges.RefillableCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.FlashData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Flash, on right click with an axe: spend a charge to teleport a short way forward. Charges come back one at a time
 * while the player has Flash equipped, whatever they hold.
 * <p>
 * The listener skill refused a use with no charges in {@code canUse}; here that is {@link #beforeCosts}. Its recharge
 * loop ran every 100 ms for every tracked player; it is now a background interaction on the tick input, which acts
 * every second tick so the pace is the same.
 */
@Singleton
public class FlashInteraction extends SkillInteraction<Flash> implements RefillableCharges {

    private final TeleportRules teleportRules;
    private final CooldownManager cooldowns;
    private final ActorStateStore state;
    private final List<SkillInteraction<Flash>> background;

    @Inject
    FlashInteraction(Flash skill, SkillLevelService levels, SkillCosts costs, TeleportRules teleportRules,
                     CooldownManager cooldowns, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.teleportRules = teleportRules;
        this.cooldowns = cooldowns;
        this.state = state;
        this.background = List.of(new Recharge());
    }

    @Override
    public @NotNull List<SkillInteraction<Flash>> getBackground() {
        return background;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final FlashData flashData = state.get(player.getUniqueId(), Flash.CHARGES).orElse(null);
        if (flashData != null && flashData.getCharges() > 0) {
            return null;
        }

        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.flash.no-charges", skill.getDisplayName().color(NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location origin = player.getLocation();
        Teleports.teleportForward(teleportRules, player, skill.getTeleportDistance(level), false, success -> {
            if (!Boolean.TRUE.equals(success)) {
                return;
            }

            // Lessen charges and add cooldown to prevent from instantly getting a flash charge if they're full
            FlashData flashData = state.get(player.getUniqueId(), Flash.CHARGES).orElse(null);
            if (flashData == null) {
                return;
            }

            final int curCharges = flashData.getCharges();
            if (curCharges >= skill.getMaxCharges(player, level)) {
                cooldowns.use(player, skill.getName(), skill.stat(player, SkillStat.COOLDOWN, skill.getRechargeSeconds(level)), false, true, true);
            }

            final int newCharges = Math.max(0, curCharges - 1);
            flashData.setCharges(newCharges);

            // Cues
            notifyCharges(player, newCharges);
            final Location lineStart = origin.add(0.0, player.getHeight() / 2, 0.0);
            final Location lineEnd = player.getLocation().clone().add(0.0, player.getHeight() / 2, 0.0);
            final VectorLine line = VectorLine.withStepSize(lineStart, lineEnd, 0.25f);
            for (Location point : line.toLocations()) {
                Particle.FIREWORK.builder().location(point).count(2).receivers(100).speed(0).spawn();
            }

            player.getWorld().playSound(origin, Sound.ENTITY_WITHER_SHOOT, 0.4F, 1.2F);
            player.getWorld().playSound(origin, Sound.ENTITY_SILVERFISH_DEATH, 1.0F, 1.6F);
        });
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    public void refillCharges(@NotNull Player player) {
        final int level = levels.getEffectiveLevel(player, skill);
        state.get(player.getUniqueId(), Flash.CHARGES).ifPresent(data -> {
            data.setCharges(skill.getMaxCharges(player, level));
            notifyCharges(player, data.getCharges());
        });
    }

    private void notifyCharges(Player player, int charges) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.flash.charges", Component.text(String.valueOf(charges), NamedTextColor.YELLOW));
    }

    /** Gives back a charge each time the recharge cooldown has run out, up to the most the level allows. */
    private final class Recharge extends SkillInteraction<Flash> {

        private Recharge() {
            super(FlashInteraction.this.skill, InteractionInputs.TICK, FlashInteraction.this.levels,
                    FlashInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 2 != 0) {
                return InteractionResult.Success.ADVANCE; // the listener's loop ran every 100 ms
            }

            final FlashData data = state.get(player.getUniqueId(), Flash.CHARGES).orElse(null);
            if (data == null || data.getCharges() >= skill.getMaxCharges(player, level)) {
                return InteractionResult.Success.ADVANCE;
            }

            if (!cooldowns.use(player, skill.getName(), skill.stat(player, SkillStat.COOLDOWN, skill.getRechargeSeconds(level)), false, true, false) &&
                    player.getGameMode() != GameMode.SPECTATOR
            ) {
                return InteractionResult.Success.ADVANCE; // not enough time has passed
            }

            // add a charge
            data.addCharge();
            notifyCharges(player, data.getCharges());
            return InteractionResult.Success.ADVANCE;
        }
    }
}
