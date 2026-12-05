package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.events.EffectClearEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MAGIC;

/**
 * Leech, on right click with a sword: prepares the next melee hit, which tethers the warlock to its target and up to
 * a few enemies near it. Each link drains health from its target into the warlock every second while it holds.
 * <p>
 * Preparing it again while it is prepared is refused with the message {@code PrepareSkill.canUse} sent, in
 * {@link #beforeCosts}. The hit that spends it was a damage listener at {@code NORMAL} and is now a background
 * interaction there. The tether's reach goes through {@link SkillStat#RANGE} and the drain through
 * {@link SkillStat#DAMAGE}.
 * <p>
 * <b>Why this is still a listener.</b> The links outlive the hit and are between entities that don't have Leech: a
 * link breaks when either end dies, quits, is cleansed, walks out of range or behind a wall. Those are events about the
 * linked entities, not inputs of the warlock, so they stay handlers here, over the same list of links the skill kept.
 */
@Singleton
public class LeechInteraction extends SkillInteraction<Leech> implements Listener {

    private final List<LeechData> leechData = new ArrayList<>();
    private final List<LeechData> removeList = new ArrayList<>();
    private final DamageEventProcessor damageEventProcessor;
    private final CooldownManager cooldowns;
    private final ClientManager clients;
    private final ActorStateStore state;
    private final List<SkillInteraction<Leech>> background;

    /**
     * One link of a warlock's tether.
     *
     * @param owner    the warlock
     * @param linkedTo the end the drain comes from
     * @param target   the end that is drained
     */
    record LeechData(Player owner, LivingEntity linkedTo, LivingEntity target) {
    }

    @Inject
    LeechInteraction(Leech skill, SkillLevelService levels, SkillCosts costs,
                     DamageEventProcessor damageEventProcessor, CooldownManager cooldowns, ClientManager clients,
                     ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.cooldowns = cooldowns;
        this.clients = clients;
        this.state = state;
        this.background = List.of(new Hit());
    }

    @Override
    public @NotNull List<SkillInteraction<Leech>> getBackground() {
        return background;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (skill.isPrepared(player)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.already-prepared", skill.getDisplayName().color(NamedTextColor.GREEN));
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        state.set(player.getUniqueId(), Leech.PREPARED, true);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the links in play
     */
    @NotNull List<LeechData> links() {
        return leechData;
    }

    /**
     * The prepared hit: tether the target, and the enemies near it.
     *
     * @return the target tethered, or null if this hit didn't spend the prepared Leech
     */
    @Nullable LivingEntity hit(@NotNull Player damager, int level, @NotNull DamageEvent event) {
        if (!event.isDamageeLiving()) return null;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return null;
        if (state.remove(damager.getUniqueId(), Leech.PREPARED).isEmpty()) return null;

        final LivingEntity damagee = Objects.requireNonNull(event.getLivingDamagee());
        leechData.add(new LeechData(damager, damager, damagee));
        chainEnemies(damager, level, damagee);

        cooldowns.removeCooldown(damager, skill.getName(), true);
        cooldowns.use(damager, skill.getName(), skill.getCooldown(damager, level), skill.showCooldownFinished());
        return damagee;
    }

    /**
     * Hemorrhage (CLANS-304): every enemy the tether reached from {@code target} chains on to the nearest enemy within
     * {@code hopRange} of it that isn't tethered yet, one more link at the end of each.
     *
     * @return how many links were added
     */
    int hemorrhage(@NotNull Player owner, @NotNull LivingEntity target, double hopRange) {
        final List<LivingEntity> reached = new ArrayList<>();
        for (LeechData leech : leechData) {
            if (leech.owner().equals(owner) && leech.linkedTo().equals(target)) {
                reached.add(leech.target());
            }
        }

        int added = 0;
        for (LivingEntity from : reached) {
            final List<LivingEntity> candidates = new ArrayList<>();
            UtilEntity.getNearbyEntities(owner, from.getLocation(), hopRange, EntityProperty.ENEMY)
                    .forEach(nearby -> candidates.add(nearby.get()));
            candidates.sort(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(from.getLocation())));
            for (LivingEntity next : candidates) {
                if (isNotLinked(owner, next)) {
                    leechData.add(new LeechData(owner, from, next));
                    added++;
                    break;
                }
            }
        }
        return added;
    }

    /**
     * @param hopRange how far each enemy the tether reached chains on to one more
     * @return the prepared hit, with Hemorrhage's extra links
     */
    @NotNull SkillInteraction<Leech> hemorrhageHit(double hopRange) {
        return new Hit(hopRange);
    }

    private double range(@NotNull Player owner, int level) {
        return skill.stat(owner, SkillStat.RANGE, skill.getRange(level));
    }

    private void chainEnemies(Player player, int level, LivingEntity link) {
        int currentLinked = 0;
        for (var entAData : UtilEntity.getNearbyEntities(player, link.getLocation(), range(player, level), EntityProperty.ENEMY)) {
            if (currentLinked >= skill.getMaximumEnemies(level)) {
                return;
            }

            LivingEntity entA = entAData.get();
            if (isNotLinked(player, entA)) {
                leechData.add(new LeechData(player, link, entA));
                currentLinked++;
            }
        }
    }

    private void removeLinks(LivingEntity link) {
        List<LivingEntity> children = new ArrayList<>();
        leechData.forEach(leech -> {
            if (leech.linkedTo().getUniqueId().equals(link.getUniqueId()) || leech.target().getUniqueId().equals(link.getUniqueId())) {
                children.add(leech.target());
                children.add(leech.linkedTo());
                removeList.add(leech);
            }
        });

        children.forEach(ent -> leechData.forEach(leech -> {
            if (leech.linkedTo().getUniqueId().equals(ent.getUniqueId()) || leech.target().getUniqueId().equals(ent.getUniqueId())) {
                removeList.add(leech);
            }
        }));
    }

    private void breakChain(LeechData leech) {
        leechData.forEach(l -> {
            if (l.owner().getUniqueId().equals(leech.owner().getUniqueId())) {
                removeList.add(l);
            }
        });
    }

    private boolean isNotLinked(Player player, LivingEntity ent) {
        if (player.equals(ent)) return false;
        for (LeechData leech : leechData) {
            if (leech.owner().equals(player)) {
                if (leech.linkedTo().equals(ent) || leech.target().equals(ent)) {
                    return false;
                }
            }
        }

        return true;
    }

    @UpdateEvent
    public void onLeech() {
        if (!removeList.isEmpty()) {
            leechData.removeIf(removeList::contains);
            removeList.clear();
        }
    }

    @UpdateEvent(delay = 250)
    public void chain() {
        for (LeechData leech : leechData) {
            if (leech.linkedTo() == null || leech.target() == null || leech.owner() == null) {
                removeList.add(leech);
                continue;
            }

            if (leech.linkedTo().isDead() || leech.owner().isDead() || !leech.linkedTo().isValid() || UtilEntity.isRemoved(leech.linkedTo())) {
                if (leech.owner().isDead()) {
                    breakChain(leech);
                }
                removeList.add(leech);
                continue;
            }
            int level = levels.getEffectiveLevel(leech.owner(), skill);
            if (leech.target().getLocation().distance(leech.linkedTo().getLocation()) > range(leech.owner(), level)) {
                if (leech.linkedTo().getUniqueId().equals(leech.owner().getUniqueId())) {
                    breakChain(leech);
                }
                removeList.add(leech);
            }
        }
    }

    @UpdateEvent(delay = 125)
    public void display() {
        for (LeechData leech : leechData) {
            if (leech.linkedTo() == null || leech.target() == null || leech.owner() == null) {
                continue;
            }

            Location loc = leech.linkedTo().getLocation();
            Vector v = leech.target().getLocation().toVector().subtract(loc.toVector());
            if (!leech.target().getWorld().equals(leech.linkedTo().getWorld())) continue;

            double distance = leech.linkedTo().getLocation().distance(leech.target().getLocation());
            int level = levels.getEffectiveLevel(leech.owner(), skill);
            boolean remove = false;
            if (distance > range(leech.owner(), level)) continue;
            for (double i = 0.5; i < distance; i += 0.5) {

                v.multiply(i);
                loc.add(v);
                if (BlockKinds.solid(loc.getBlock()) && BlockKinds.solid(loc.clone().add(0, 1, 0).getBlock())) {
                    remove = true;
                }
                Particle.DUST.builder().location(loc.clone().add(0, 0.7, 0)).receivers(30).color(230, 0, 0).speed(0).spawn();
                loc.subtract(v);
                v.normalize();
            }

            if (remove) {
                removeList.add(leech);
            }
        }
    }

    @UpdateEvent(delay = 1000)
    public void dealDamage() {
        for (LeechData leech : leechData) {
            int level = levels.getEffectiveLevel(leech.owner(), skill);
            DamageEvent leechDmg = new DamageEvent(leech.target(),
                    leech.owner(),
                    null,
                    new SkillDamageCause(skill, true).withCategory(MAGIC),
                    skill.stat(leech.owner(), SkillStat.DAMAGE, skill.getLeechedHealth(level)),
                    skill.getName());
            damageEventProcessor.processDamageEvent(leechDmg);
            double actualHeal = UtilEntity.health(leech.owner(), skill.getLeechedHealth(level));
            clients.search().online(leech.owner()).getStatContainer().incrementStat(ClientStat.HEAL_LEECH, actualHeal);
        }
    }

    @EventHandler
    public void removeOnDeath(EntityDeathEvent e) {
        removeLinks(e.getEntity());
    }

    @EventHandler
    public void onEffectClear(EffectClearEvent event) {
        leechData.forEach(leech -> {
            if (leech.target().equals(event.getPlayer())) {
                removeList.add(leech);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeLinks(event.getPlayer());
    }

    /** The prepared melee hit. */
    private final class Hit extends SkillInteraction<Leech> {

        /** How far Hemorrhage chains on from each enemy reached; 0 for Leech's own hit. */
        private final double hopRange;

        private Hit() {
            this(0);
        }

        private Hit(double hopRange) {
            super(LeechInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    LeechInteraction.this.levels, LeechInteraction.this.costs);
            this.hopRange = hopRange;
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
                final LivingEntity target = hit(player, level, event);
                if (target != null && hopRange > 0) {
                    hemorrhage(player, target, hopRange);
                }
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
