package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Hold Position, on dropping a weapon: resistance and slowness for a few seconds, with no jumping or sprinting. While
 * the knight has resistance, hits taken deal no knockback; that runs on damage taken at {@code HIGHEST}, where its
 * listener ran.
 * <p>
 * It was a toggle skill, used through {@code PlayerUseToggleSkillEvent}. It now fires the same use event as every
 * active skill on interactions, so its gates, costs and "used" message are unchanged.
 */
@Singleton
public class HoldPositionInteraction extends SkillInteraction<HoldPosition> {

    private final Champions champions;
    private final EffectManager effects;
    private final List<SkillInteraction<HoldPosition>> background;

    @Inject
    HoldPositionInteraction(HoldPosition skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                            EffectManager effects, ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.background = List.of(new Steadfast());
        addStartCondition(drops.weaponDropped());
    }

    @Override
    public @NotNull List<SkillInteraction<HoldPosition>> getBackground() {
        return background;
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        long duration = (long) (skill.getDuration(level) * 1000);
        effects.addEffect(player, player, EffectTypes.RESISTANCE, skill.resistanceStrength, duration);
        effects.addEffect(player, player, EffectTypes.SLOWNESS, skill.slownessStrength, duration);
        effects.addEffect(player, player, EffectTypes.NO_JUMP, duration);
        effects.addEffect(player, player, EffectTypes.NO_SPRINT, duration);
        player.setSprinting(false);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1F, 0.5F);

        long durationTicks = (long) (skill.getDuration(level) * 20);
        new BukkitRunnable() {
            long ticksRun = 0;

            @Override
            public void run() {
                final int current = levels.getEffectiveLevel(player, skill);
                if (ticksRun > durationTicks || current <= 0) {
                    UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ended", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(current), NamedTextColor.GREEN));
                    this.cancel();
                    return;
                }

                spawnMobSpellParticles(player);
                ticksRun++;
            }
        }.runTaskTimer(champions, 0, 1);
        return InteractionResult.Success.ADVANCE;
    }

    private void spawnMobSpellParticles(Player player) {
        Location loc = player.getLocation();
        Random random = UtilMath.RANDOM;
        for (int i = 0; i < 5; i++) {
            double x = loc.getX() + (random.nextDouble() - 0.5) * 0.9;
            double y = loc.getY() + (0.25 + (random.nextDouble() - 0.5) * 0.9);
            double z = loc.getZ() + (random.nextDouble() - 0.5) * 0.9;
            player.getWorld().spawnParticle(Particle.ENTITY_EFFECT, new Location(loc.getWorld(), x, y, z), 0, 0.5, 0.5, 0.5, 0, org.bukkit.Color.BLACK);
        }
    }

    void steadfast(Player player, DamageEvent event) {
        if (player.hasPotionEffect(PotionEffectType.RESISTANCE)) {
            event.setKnockback(false);
        }
    }

    /** No knockback while the knight has resistance. */
    private final class Steadfast extends SkillInteraction<HoldPosition> {

        private Steadfast() {
            super(HoldPositionInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    HoldPositionInteraction.this.levels, HoldPositionInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                steadfast(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
