package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Agility, on right click with an axe: speed for the skill's duration, during which the ranger takes less damage and
 * no knockback. It ends early after too many swings in a row that hit nothing.
 * <p>
 * While it lasts it is kept in the actor scope (dropped on quit or death, as the listener's map was). Its particles
 * and its end are a background interaction on the tick input; the damage reduction is one on damage taken, and a
 * melee hit resetting the missed swings one on damage dealt, both at {@code NORMAL} where the listener ran. The
 * duration goes through the stat lookup.
 * <p>
 * It stays a {@link Listener} for the missed swings: a swing with whatever the ranger holds counts, and a left click
 * only reaches the chain of the held weapon.
 */
@Singleton
public class AgilityInteraction extends SkillInteraction<Agility> implements Listener {

    /** The ranger's Agility while it lasts. */
    static final ActorKey<Active> ACTIVE = ActorKey.of("agility:active");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<Agility>> background;

    @Inject
    AgilityInteraction(Agility skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                       ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                        (player, level, context) -> tick(player, level, System.currentTimeMillis())),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        damageTaken(player, level, event);
                    }
                }),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    final Active active = state.get(player.getUniqueId(), ACTIVE).orElse(null);
                    if (event != null && active != null
                            && event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
                        active.missedSwings = 0;
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<Agility>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (state.get(player.getUniqueId(), ACTIVE).isPresent()) {
            return InteractionResult.Success.ADVANCE;
        }
        final double duration = skill.stat(player, SkillStat.DURATION, skill.getDuration(level));
        effects.addEffect(player, EffectTypes.SPEED, skill.getName(), speedStrength(level), (long) (duration * 1000));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5F, 0.5F);
        state.set(player.getUniqueId(), ACTIVE, new Active((long) (System.currentTimeMillis() + duration * 1000L)));
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the level of Speed it gives: the skill's, unless an override (Fleetfoot) changes it
     */
    protected int speedStrength(int level) {
        return skill.getSpeedStrength();
    }

    /** Its particles while it lasts, and its end. */
    void tick(@NotNull Player player, int level, long now) {
        final Active active = state.get(player.getUniqueId(), ACTIVE).orElse(null);
        if (active == null) {
            return;
        }
        particles(player);
        if (active.until - now <= 0) {
            deactivate(player, level);
        }
    }

    /** Less damage and no knockback while it lasts. */
    void damageTaken(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (state.get(player.getUniqueId(), ACTIVE).isPresent()) {
            event.addModifier(new SkillDamageModifier.Multiplier(skill, (1 - skill.getDamageReduction(level))));
            event.setKnockback(false);
        }
    }

    /** A swing that isn't a right click counts as missed until a melee hit says otherwise. */
    @EventHandler
    public void endOnInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) return;
        swing(event.getPlayer());
    }

    void swing(@NotNull Player player) {
        final Active active = state.get(player.getUniqueId(), ACTIVE).orElse(null);
        final int level = levels.getEffectiveLevel(player, skill);
        if (active == null || level <= 0) {
            return;
        }
        active.missedSwings++;
        if (active.missedSwings >= skill.getMaxMissedSwings(level)) {
            deactivate(player, level);
        }
    }

    private void deactivate(@NotNull Player player, int level) {
        state.remove(player.getUniqueId(), ACTIVE);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ended",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5F, 0.01F);
        effects.removeEffect(player, EffectTypes.SPEED, skill.getName());
    }

    private void particles(@NotNull Player player) {
        final Location loc = player.getLocation();
        final Random random = UtilMath.RANDOM;
        final double x = loc.getX() + (random.nextDouble() - 0.5) * 0.5;
        final double y = loc.getY() + (1 + (random.nextDouble() - 0.5) * 0.9);
        final double z = loc.getZ() + (random.nextDouble() - 0.5) * 0.5;
        new ParticleBuilder(Particle.EFFECT)
                .data(new Particle.Spell(Color.fromRGB(68, 85, 90), 1f))
                .location(new Location(loc.getWorld(), x, y, z))
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    /** Agility while it lasts: when it ends, and the swings in a row that missed. */
    static final class Active {
        final long until;
        int missedSwings;

        Active(long until) {
            this.until = until;
        }
    }
}
