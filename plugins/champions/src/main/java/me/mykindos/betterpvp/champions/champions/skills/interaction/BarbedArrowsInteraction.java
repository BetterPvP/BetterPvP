package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrows;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spike (CLANS-225), listener-heavy passive: Barbed Arrows, on the {@code DAMAGE_DEALT} trigger.
 * <p>
 * The two damage handlers become one interaction that branches on the damage cause. The marks still need a
 * per-player map: interaction context is scoped to one chain execution, and a mark has to outlive it until the next
 * melee hit. Expiry is checked lazily when a mark is read, so the per-tick loop is gone. Its "fallen out" message and
 * the arrow trail are dropped in the spike, because there is no tick or projectile-launch input to hang them on.
 */
public class BarbedArrowsInteraction extends SkillInteraction<BarbedArrows> {

    private record Mark(double damage, long hitTime) {
    }

    private final EffectManager effects;
    private final Map<UUID, WeakHashMap<LivingEntity, Mark>> marks = new ConcurrentHashMap<>();

    public BarbedArrowsInteraction(@NotNull BarbedArrows skill, @NotNull SkillChainService chains,
                                   @NotNull CooldownManager cooldowns, @NotNull EffectManager effects) {
        super(skill, chains, cooldowns);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event == null || !event.isDamageeLiving()) {
            return InteractionResult.Success.ADVANCE;
        }
        final LivingEntity target = event.getLivingDamagee();

        if (event.getProjectile() instanceof Projectile projectile
                && (projectile instanceof Arrow || projectile instanceof Trident)) {
            marks.computeIfAbsent(player.getUniqueId(), id -> new WeakHashMap<>())
                    .put(target, new Mark(skill.getDamage(level), System.currentTimeMillis()));
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ARROW_HIT, 1.0f, 1.0f);
            return InteractionResult.Success.ADVANCE;
        }

        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return InteractionResult.Success.ADVANCE;
        }

        final Map<LivingEntity, Mark> playerMarks = marks.get(player.getUniqueId());
        final Mark mark = playerMarks == null ? null : playerMarks.remove(target);
        if (mark == null) {
            return InteractionResult.Success.ADVANCE;
        }
        if (System.currentTimeMillis() - mark.hitTime() > skill.getDamageResetTime(level) * 1000) {
            return InteractionResult.Success.ADVANCE; // the mark expired before this hit
        }

        event.addModifier(new SkillDamageModifier.Flat(skill, mark.damage()));
        effects.addEffect(target, EffectTypes.SLOWNESS, skill.getSlownessStrength(level),
                (long) skill.getSlowDuration(level) * 1000L);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.barbed-arrows.extra-damage",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(mark.damage()), NamedTextColor.YELLOW));
        player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.0f, 1.0f);
        return InteractionResult.Success.ADVANCE;
    }

    public void forget(@NotNull UUID playerId) {
        marks.remove(playerId);
    }
}
