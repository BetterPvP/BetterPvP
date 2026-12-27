package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import me.mykindos.betterpvp.core.utilities.model.MultiRayTraceResult;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * Slash, on right click with a sword: dash forward, damaging every enemy in the way. Melee hits, and Slash's own,
 * take time off its cooldown.
 * <p>
 * The cooldown reduction was a damage handler at {@code HIGH} that ignored cancelled hits; it is a background
 * interaction on damage dealt at {@code HIGH}, which skips cancelled hits too. The damage and the dash go through the
 * stat lookup (damage and range).
 */
@Singleton
public class SlashInteraction extends SkillInteraction<Slash> {

    private final TeleportRules teleportRules;
    private final DamageEventProcessor damageEventProcessor;
    private final CooldownManager cooldowns;
    private final List<SkillInteraction<Slash>> background;

    @Inject
    SlashInteraction(Slash skill, SkillLevelService levels, SkillCosts costs, TeleportRules teleportRules,
                     DamageEventProcessor damageEventProcessor, CooldownManager cooldowns) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.teleportRules = teleportRules;
        this.damageEventProcessor = damageEventProcessor;
        this.cooldowns = cooldowns;
        this.background = List.of(new Rehone(this::countsForRehone));
    }

    @Override
    public @NotNull List<SkillInteraction<Slash>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location originalLocation = player.getLocation();
        final double distance = skill.stat(player, SkillStat.RANGE, skill.getDistance(level));
        Teleports.teleportForward(teleportRules, player, distance, false, success -> {
            final Location lineStart = originalLocation.add(0.0, player.getHeight() / 2, 0.0);
            Particle.SWEEP_ATTACK.builder()
                    .location(lineStart.clone().add(player.getLocation().getDirection()))
                    .count(1)
                    .receivers(30)
                    .speed(0)
                    .spawn();
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);

            if (Boolean.FALSE.equals(success)) {
                return;
            }

            final Location teleportLocation = player.getLocation();
            final Location lineEnd = teleportLocation.clone().add(0.0, player.getHeight() / 2, 0.0);
            final VectorLine line = VectorLine.withStepSize(lineStart, lineEnd, 0.25f);
            final Collection<Player> receivers = teleportLocation.getNearbyPlayers(30);
            for (Location point : line.toLocations()) {
                Particle.CRIT.builder()
                        .location(point)
                        .count(2)
                        .receivers(receivers)
                        .speed(0)
                        .spawn();
            }

            // Collision
            UtilEntity.interpolateMultiCollision(originalLocation,
                            teleportLocation,
                            0.5f,
                            ent -> UtilEntity.IS_ENEMY.test(player, ent))
                    .map(MultiRayTraceResult::stream)
                    .ifPresentOrElse(stream -> stream.map(RayTraceResult::getHitEntity)
                                    .map(LivingEntity.class::cast)
                                    .forEach(hit -> hit(player, level, hit)),
                            () -> UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.missed", skill.getDisplayName().color(NamedTextColor.GREEN)));
        });
        return InteractionResult.Success.ADVANCE;
    }

    void hit(Player caster, int level, LivingEntity hit) {
        DamageEvent cde = new DamageEvent(hit, caster, null, new SkillDamageCause(skill),
                skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(level)), "Slash");
        cde.setDamageDelay(0);
        damageEventProcessor.processDamageEvent(cde);

        if (!cde.isCancelled()) {
            hit.getWorld().playSound(hit.getLocation().add(0, 1, 0), Sound.ENTITY_PLAYER_HURT, 0.8f, 2f);
            hit.getWorld().playSound(hit.getLocation().add(0, 1, 0), Sound.ITEM_TRIDENT_HIT, 0.8f, 1.5f);

            UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target", Translations.keyOrText(hit.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
            UtilMessage.message(hit, skill.getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(caster.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        }
    }

    /** A melee hit, or Slash's own, takes time off the cooldown. */
    void rehone(Player player, int level, DamageEvent event) {
        rehone(player, level, event, this::countsForRehone);
    }

    /** Takes Slash's per-hit reduction off its cooldown for a hit {@code counts} accepts. */
    void rehone(Player player, int level, DamageEvent event, Predicate<DamageEvent> counts) {
        if (!counts.test(event)) return;
        cooldowns.reduceCooldown(player, skill.getName(), skill.getCooldownDecrease(level));
    }

    /** @return whether a hit takes time off Slash's cooldown: a melee hit, or Slash's own */
    boolean countsForRehone(DamageEvent event) {
        return event.getCause().getCategories().contains(DamageCauseCategory.MELEE) || event.hasReason(skill.getName());
    }

    /**
     * @param counts the hits that take time off the cooldown
     * @return a background interaction that takes Slash's per-hit reduction off its cooldown for each such hit the
     * assassin lands
     */
    SkillInteraction<Slash> rehoneOn(Predicate<DamageEvent> counts) {
        return new Rehone(counts);
    }

    /** The assassin lands a hit. */
    private final class Rehone extends SkillInteraction<Slash> {

        private final Predicate<DamageEvent> counts;

        private Rehone(Predicate<DamageEvent> counts) {
            super(SlashInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, SlashInteraction.this.levels,
                    SlashInteraction.this.costs);
            this.counts = counts;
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
                rehone(player, level, event, counts);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
