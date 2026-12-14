package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Vitality Spores: each arrow or trident hit leaves a spore on the target, up to a cap, for a while; a melee hit on a
 * target with one of the ranger's spores spends it and heals the ranger.
 * <p>
 * The ranger's spores are kept in their actor scope, by target. Both hits are on damage dealt at {@code NORMAL},
 * where the listener ran; the spores' particles and fading are a background interaction on the tick input. The
 * healing goes through the stat lookup.
 */
@Singleton
public class VitalitySporesInteraction extends SkillInteraction<VitalitySpores> {

    /** The ranger's spores, by target. */
    static final ActorKey<Map<LivingEntity, List<Spore>>> SPORES = ActorKey.keptOnDeath("vitality-spores:spores");

    private static final Particle.DustOptions GREEN = new Particle.DustOptions(Color.fromRGB(0, 255, 0), 0.5f);

    private final ClientManager clients;
    private final ActorStateStore state;
    private final List<SkillInteraction<VitalitySpores>> background;

    @Inject
    VitalitySporesInteraction(VitalitySpores skill, SkillLevelService levels, SkillCosts costs, ClientManager clients,
                              ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.clients = clients;
        this.state = state;
        this.background = List.of(new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                (player, level, context) -> tick(player, level, System.currentTimeMillis())));
    }

    @Override
    public @NotNull List<SkillInteraction<VitalitySpores>> getBackground() {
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

    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        final LivingEntity target = event.getLivingDamagee();
        if (event.getProjectile() instanceof Arrow || event.getProjectile() instanceof Trident) {
            final Map<LivingEntity, List<Spore>> spores = state.get(player.getUniqueId(), SPORES).orElseGet(WeakHashMap::new);
            final List<Spore> onTarget = spores.computeIfAbsent(target, t -> new ArrayList<>());
            if (onTarget.size() < skill.getMaxSporeCharges(level)) {
                onTarget.add(new Spore((Math.random() - 0.5) * 2, Math.random() * 2, (Math.random() - 0.5) * 2,
                        System.currentTimeMillis()));
            }
            state.set(player.getUniqueId(), SPORES, spores);
            return;
        }
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        final Map<LivingEntity, List<Spore>> spores = state.get(player.getUniqueId(), SPORES).orElse(null);
        final List<Spore> onTarget = spores == null ? null : spores.get(target);
        if (onTarget == null || onTarget.isEmpty()) {
            return;
        }
        onTarget.removeFirst();
        if (onTarget.isEmpty()) {
            spores.remove(target);
        }
        final double actualHeal = UtilEntity.health(player, skill.stat(player, SkillStat.HEALING, skill.getHealing(level)));
        clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_VITALITY_SPORES, actualHeal);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.4F, 1.5F);
        player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.5, 0), 5, 0.5, 0.5, 0.5, 0);
    }

    /** The spores fade in time; until then the ranger sees them on their targets. */
    void tick(@NotNull Player player, int level, long now) {
        final Map<LivingEntity, List<Spore>> spores = state.get(player.getUniqueId(), SPORES).orElse(null);
        if (spores == null) {
            return;
        }
        final double fade = skill.getSporeRemovalTime(level) * 1000;
        spores.forEach((target, onTarget) -> onTarget.removeIf(spore -> {
            if (now - spore.appliedTime > fade) {
                return true;
            }
            new ParticleBuilder(Particle.DUST)
                    .location(target.getLocation().add(spore.xOffset, spore.yOffset, spore.zOffset))
                    .count(1)
                    .offset(0.0, 0.0, 0.0)
                    .data(GREEN)
                    .receivers(player)
                    .spawn();
            return false;
        }));
        spores.values().removeIf(List::isEmpty);
        if (spores.isEmpty()) {
            state.remove(player.getUniqueId(), SPORES);
        }
    }

    /** A spore on a target: where on them it shows, and when it was left. */
    record Spore(double xOffset, double yOffset, double zOffset, long appliedTime) {
    }
}
