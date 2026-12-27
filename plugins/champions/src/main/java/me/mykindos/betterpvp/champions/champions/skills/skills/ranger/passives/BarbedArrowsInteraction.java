package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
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
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Barbed Arrows: an arrow or trident hit barbs its target; the ranger's next melee hit on them within the reset time
 * deals bonus damage and slows them.
 * <p>
 * The barbs are kept in the ranger's actor scope, by target (dropped on the ranger's quit or death, as the listener's
 * map was). Both hits are on damage dealt at {@code NORMAL}, where the listener ran; the barbs falling out are a
 * background interaction on the tick input, and a dead target's barb goes quietly. Shots get their trail as
 * {@link RangerShot}s, from the bow shot and a thrown trident's launch. The bonus goes through the stat lookup.
 */
@Singleton
public class BarbedArrowsInteraction extends SkillInteraction<BarbedArrows> {

    /** The ranger's barbs, by target. */
    static final ActorKey<Map<LivingEntity, Barb>> BARBS = ActorKey.of("barbed-arrows:barbs");

    private final SkillProjectiles projectiles;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<BarbedArrows>> background;

    @Inject
    BarbedArrowsInteraction(BarbedArrows skill, SkillLevelService levels, SkillCosts costs, SkillProjectiles projectiles,
                            EffectManager effects, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.projectiles = projectiles;
        this.effects = effects;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs, (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null && event.getProjectile() instanceof Arrow arrow) {
                        trail(player, arrow);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_LAUNCH, levels, costs, (player, level, context) -> {
                    if (context.getOrNull(InputMeta.PROJECTILE) instanceof Trident trident) {
                        trail(player, trident);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                        (player, level, context) -> expire(player, level, System.currentTimeMillis())));
    }

    @Override
    public @NotNull List<SkillInteraction<BarbedArrows>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null && event.isDamageeLiving()) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    private void trail(@NotNull Player player, @NotNull Projectile projectile) {
        projectiles.track(player, skill, new RangerShot(projectile, location -> Particle.ENCHANTED_HIT.builder()
                .count(1)
                .speed(0)
                .offset(0.0, 0.0, 0.0)
                .location(location)
                .receivers(30)
                .spawn(), 1));
    }

    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        final LivingEntity damagee = event.getLivingDamagee();
        if (event.getProjectile() instanceof Arrow || event.getProjectile() instanceof Trident) {
            final Map<LivingEntity, Barb> barbs = state.get(player.getUniqueId(), BARBS).orElseGet(WeakHashMap::new);
            barbs.put(damagee, new Barb(skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)), System.currentTimeMillis()));
            state.set(player.getUniqueId(), BARBS, barbs);
            RangerShot.take(projectiles, player, skill, event.getProjectile());
            damagee.getWorld().playSound(damagee.getLocation(), Sound.ENTITY_ARROW_HIT, 1.0f, 1.0f);
            return;
        }
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        final Map<LivingEntity, Barb> barbs = state.get(player.getUniqueId(), BARBS).orElse(null);
        final Barb barb = barbs == null ? null : barbs.remove(damagee);
        if (barb == null) {
            return;
        }
        if (barbs.isEmpty()) {
            state.remove(player.getUniqueId(), BARBS);
        }
        event.addModifier(new SkillDamageModifier.Flat(skill, barb.damage()));
        effects.addEffect(damagee, EffectTypes.SLOWNESS, skill.getSlownessStrength(level),
                (long) (skill.getSlowDuration(level) * 1000L));
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.barbed-arrows.extra-damage",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(barb.damage()), NamedTextColor.YELLOW));
        player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.0f, 1.0f);
    }

    /** A barb falls out once the reset time has passed. */
    void expire(@NotNull Player player, int level, long now) {
        final Map<LivingEntity, Barb> barbs = state.get(player.getUniqueId(), BARBS).orElse(null);
        if (barbs == null) {
            return;
        }
        final double reset = skill.getDamageResetTime(level) * 1000;
        barbs.entrySet().removeIf(entry -> {
            if (entry.getKey().isDead()) {
                return true;
            }
            if (now - entry.getValue().hitTime() > reset) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.barbed-arrows.fallen-out",
                        skill.getDisplayName().color(NamedTextColor.GREEN), Translations.keyOrText(entry.getKey().getName()));
                return true;
            }
            return false;
        });
        if (barbs.isEmpty()) {
            state.remove(player.getUniqueId(), BARBS);
        }
    }

    /** A barb in a target: its bonus damage, and when it went in. */
    record Barb(double damage, long hitTime) {
    }
}
