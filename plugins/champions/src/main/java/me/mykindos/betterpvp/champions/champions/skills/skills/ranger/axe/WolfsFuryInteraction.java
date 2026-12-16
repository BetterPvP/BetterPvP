package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import com.destroystokyo.paper.ParticleBuilder;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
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
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Wolfs Fury, on right click with an axe: strength for the skill's duration, during which the ranger's melee hits
 * deal no knockback. It ends early after too many swings in a row that hit nothing.
 * <p>
 * While it lasts it is kept in the actor scope (dropped on quit or death). Its particles and its end are a background
 * interaction on the tick input; a melee hit (no knockback, and the missed swings reset) is one on damage dealt at
 * {@code NORMAL}, where the listener ran. The duration goes through the stat lookup.
 * <p>
 * It stays a {@link Listener} for the missed swings: every arm swing counts, whatever the ranger holds, and a left
 * click only reaches the chain of the held weapon.
 */
@Singleton
public class WolfsFuryInteraction extends SkillInteraction<WolfsFury> implements Listener {

    /** The ranger's Wolfs Fury while it lasts. */
    static final ActorKey<Active> ACTIVE = ActorKey.of("wolfs-fury:active");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<WolfsFury>> background;

    @Inject
    WolfsFuryInteraction(WolfsFury skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                         ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                        (player, level, context) -> tick(player, level, System.currentTimeMillis())),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        hit(player, event);
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<WolfsFury>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final double duration = skill.stat(player, SkillStat.DURATION, skill.getDuration(level));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_GROWL, 2f, 1.2f);
        state.set(player.getUniqueId(), ACTIVE, new Active((long) (System.currentTimeMillis() + duration * 1000L)));
        effects.addEffect(player, EffectTypes.STRENGTH, skill.getName(), skill.getStrengthLevel(level), (long) (duration * 1000L));
        return InteractionResult.Success.ADVANCE;
    }

    /** Its particles while it lasts, and its end. */
    void tick(@NotNull Player player, int level, long now) {
        final Active active = state.get(player.getUniqueId(), ACTIVE).orElse(null);
        if (active == null) {
            return;
        }
        new ParticleBuilder(Particle.DUST)
                .location(player.getLocation().add(0, 1, 0))
                .count(1)
                .offset(0.3, 0.6, 0.3)
                .speed(0)
                .receivers(60)
                .data(new Particle.DustOptions(Color.fromRGB(255, 0, 0), 0.75F))
                .spawn();
        if (active.until - now <= 0) {
            deactivate(player, level);
        }
    }

    /** A melee hit while it lasts: no knockback, and the missed swings start over. */
    void hit(@NotNull Player player, @NotNull DamageEvent event) {
        final Active active = state.get(player.getUniqueId(), ACTIVE).orElse(null);
        if (active == null || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        event.setKnockback(false);
        event.addReason(skill.getName());
        active.missedSwings = 0;
    }

    /** Every swing counts as missed until a melee hit says otherwise. */
    @EventHandler
    public void onMiss(PlayerArmSwingEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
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
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_WHINE, 2f, 1);
        effects.removeEffect(player, EffectTypes.STRENGTH, skill.getName());
    }

    /** Wolfs Fury while it lasts: when it ends, and the swings in a row that missed. */
    static final class Active {
        final long until;
        int missedSwings;

        Active(long until) {
            this.until = until;
        }
    }
}
