package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.libraryaddict.disguise.DisguiseAPI;
import me.libraryaddict.disguise.disguisetypes.Disguise;
import me.libraryaddict.disguise.disguisetypes.PlayerDisguise;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.HealthSacrifice;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.utilities.MobPathfinder;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.data.CustomDataType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vindicator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Clone, on right click with an axe: the warlock pays health to send a clone of themself leaping forward, which hunts
 * a nearby enemy, and blinds and slows whoever it hits while healing the warlock. The listener skill's {@code canUse},
 * which refused a use that would leave the warlock at 1 health or less, is {@link #beforeCosts}; its {@code activate}
 * refusals (protection, a clone already out) stay in {@link #start}, after the costs, as before.
 * <p>
 * <b>Why this is still a listener.</b> The clone is a mob that outlives the click: who it targets, what it hits, how
 * other players' skills see it, and its death are events about the clone, not inputs of the warlock. They stay
 * handlers here, over the same map of clones the skill kept, which outlives the owner's death as it did (their death
 * removes the clone).
 */
@Singleton
public class CloneInteraction extends SkillInteraction<Clone> implements Listener {

    /** Each warlock's clones out in the world: one, or up to two with Twin Shade (CLANS-304). */
    private final WeakHashMap<Player, List<CloneData>> clones = new WeakHashMap<>();
    private final Champions champions;
    private final ChampionsManager championsManager;

    /**
     * A clone out in the world.
     *
     * @param expires when it is removed, in epoch millis
     * @param scope   the marks of the cast that made it, which its hits read their numbers inside (an echo's)
     */
    private record CloneData(Vindicator mob, MobPathfinder pathFinder, long expires, CastScope.Captured scope) {
    }

    @Inject
    CloneInteraction(Clone skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                     ChampionsManager championsManager) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.championsManager = championsManager;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return HealthSacrifice.refuse(player, skill, level, skill.getHealthReduction(level));
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return spawn(player, level, 1);
    }

    /**
     * Sends a clone out, unless the warlock already has {@code maxClones} out.
     *
     * @param maxClones how many of the warlock's clones may be out at once: 1, or 2 with Twin Shade
     */
    @NotNull InteractionResult spawn(@NotNull Player player, int level, int maxClones) {
        if (championsManager.getEffects().hasEffect(player, EffectTypes.PROTECTION)) {
            UtilMessage.message(player, "core.prefix.clone", "champions.skill.protection");
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        // Check if player already has a clone - mainly to prevent op'd players from spamming clones
        if (cloneCount(player) >= maxClones) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }

        double healthReduction = skill.getHealthReduction(level);
        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        final Disguise disguise = createDisguise(player);
        DisguiseAPI.disguiseNextEntity(disguise); // Apparently fixes a client crash

        final Vindicator clone = (Vindicator) player.getWorld().spawnEntity(player.getLocation(), EntityType.VINDICATOR);

        setCloneProperties(clone, player);

        // leap the clone forward
        final VelocityData velocityData = new VelocityData(clone.getLocation().getDirection(), skill.getLeapStrength(), false, 0.0D, 0.2D, 1.0D, false);
        UtilVelocity.velocity(clone, player, velocityData, VelocityType.CUSTOM);

        // Find nearby enemies relative to the clones location after teleporting
        List<LivingEntity> nearbyEnemies = UtilEntity.getNearbyEnemies(player, clone.getLocation(), 24);
        nearbyEnemies.remove(clone);
        nearbyEnemies.removeIf(entity -> !player.canSee(entity));
        nearbyEnemies.removeIf(entity -> entity instanceof Vindicator c && UtilEntity.getRelation(getCloneOwner(c), player) == EntityProperty.FRIENDLY);

        LivingEntity initTarget = null;
        if (!nearbyEnemies.isEmpty()) {
            // Pick a random nearby enemy
            initTarget = nearbyEnemies.get(UtilMath.randomInt(nearbyEnemies.size()));
        }

        // The clone has always lived whole seconds: the duration is truncated before it becomes millis
        final long lifetime = (long) skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000;
        MobPathfinder mobPathfinder = new MobPathfinder(champions, clone, initTarget);
        track(player, clone, mobPathfinder, System.currentTimeMillis() + lifetime);
        Bukkit.getMobGoals().addGoal(clone, 0, mobPathfinder);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the player's clone, if they have one out
     */
    @Nullable Vindicator cloneOf(@NotNull Player player) {
        final List<CloneData> data = clones.get(player);
        return data == null || data.isEmpty() ? null : data.getFirst().mob();
    }

    /**
     * Keeps a clone of the warlock's as one of theirs that is out, until {@code expires}.
     */
    void track(@NotNull Player player, @NotNull Vindicator clone, @NotNull MobPathfinder pathFinder, long expires) {
        clones.computeIfAbsent(player, owner -> new ArrayList<>()).add(new CloneData(clone, pathFinder, expires, CastScope.capture()));
    }

    /**
     * @return how many clones the player has out
     */
    int cloneCount(@NotNull Player player) {
        final List<CloneData> data = clones.get(player);
        return data == null ? 0 : data.size();
    }

    /**
     * @return whether this clone is one of a warlock's that is still out
     */
    private boolean isClone(@NotNull Vindicator mob) {
        final List<CloneData> data = clones.get(getCloneOwner(mob));
        return data != null && data.stream().anyMatch(clone -> clone.mob() == mob);
    }

    @UpdateEvent(delay = 100)
    public void onUpdate() {
        Iterator<Map.Entry<Player, List<CloneData>>> it = clones.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<Player, List<CloneData>> entry = it.next();
            Player player = entry.getKey();

            if (player == null || !player.isOnline()) {
                it.remove();
                entry.getValue().forEach(data -> removeClone(data.mob()));
                continue;
            }

            // Each clone keeps its own lifetime: the second of two goes when its own time is up
            final boolean unequipped = levels.getEffectiveLevel(player, skill) <= 0;
            final Iterator<CloneData> own = entry.getValue().iterator();
            while (own.hasNext()) {
                final CloneData data = own.next();
                if (data.mob() == null) {
                    own.remove();
                    continue;
                }
                if (unequipped || System.currentTimeMillis() >= data.expires()) {
                    own.remove();
                    removeClone(data.mob());
                }
            }
            if (entry.getValue().isEmpty()) {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onEntityTarget(EntityTargetEvent event) {
        if (event.getEntity() instanceof Vindicator clone && event.getTarget() instanceof Player target && clones.containsKey(getCloneOwner(clone))) {
            final Player player = getCloneOwner(clone);
            if (UtilEntity.getRelation(player, target) == EntityProperty.FRIENDLY) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDamageEvent(DamageEvent event) {
        if (!event.isDamageeLiving()) return;

        // Lock/Switch clone onto player being damaged by its owner.
        if (event.getDamager() instanceof Player damager && clones.containsKey(damager)) {

            if (event.getDamagee() instanceof Vindicator clone && UtilEntity.getRelation(getCloneOwner(clone), damager) == EntityProperty.FRIENDLY) {
                event.setCancelled(true);
                return;
            }

            clones.get(damager).forEach(data -> data.pathFinder().setTarget(event.getLivingDamagee()));
            return;
        }

        if (event.getDamager() instanceof Vindicator clone && !event.isCancelled()) {
            Player cloneOwner = getCloneOwner(clone);
            if (clones.containsKey(cloneOwner)) {

                event.setDamage(0);
                event.addReason(skill.getName());

                StatContainer statContainer = championsManager.getClientManager().search().online(cloneOwner).getStatContainer();

                double actualHeal = UtilEntity.health(cloneOwner, skill.getHealthRegen(1));
                statContainer.incrementStat(ClientStat.HEAL_CLONE, actualHeal);
                statContainer.incrementStat(ClientStat.CLONE_ATTACK, 1);

                final LivingEntity target = event.getLivingDamagee();
                scopeOf(cloneOwner, clone).run(() -> sendEffects(cloneOwner, target));
                return;
            }
        }

        if (event.getDamagee() instanceof Vindicator clone && event.getDamager() instanceof Player player && clones.containsKey(getCloneOwner(clone))) {
            if (UtilEntity.getRelation(getCloneOwner(clone), player) == EntityProperty.FRIENDLY) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onEntityPropertyEvent(GetEntityRelationshipEvent event) {
        if (!(event.getTarget() instanceof Vindicator vindicator)) return;

        final Player owner = getCloneOwner(vindicator);
        if (!clones.containsKey(owner)) return;
        event.setEntityProperty(UtilEntity.getRelation(event.getEntity(), owner));
    }

    @EventHandler
    public void onFetchNearbyEntityEvent(FetchNearbyEntityEvent<LivingEntity> event) {
        event.getEntities().forEach(keyValue -> {
            if (!(keyValue.getKey() instanceof Vindicator vindicator)) return;

            final Player owner = getCloneOwner(vindicator);
            if (!clones.containsKey(owner)) return;
            keyValue.setValue(UtilEntity.getRelation(event.getSource(), owner));
        });
    }

    @EventHandler
    public void onDeathEvent(EntityDeathEvent event) {
        if (event.getEntity() instanceof Vindicator clone && isClone(clone)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            final Player owner = getCloneOwner(clone);
            final List<CloneData> own = clones.get(owner);
            own.removeIf(data -> data.mob() == clone);
            if (own.isEmpty()) {
                clones.remove(owner);
            }
            removeClone(clone);
            return;
        }
        if (event.getEntity() instanceof Player player && clones.containsKey(player)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            clones.remove(player).forEach(data -> removeClone(data.mob()));
        }
    }

    /**
     * @return the marks of the cast that made the clone
     */
    private @NotNull CastScope.Captured scopeOf(@Nullable Player owner, @NotNull Vindicator mob) {
        final List<CloneData> data = clones.get(owner);
        return data == null ? CastScope.Captured.NONE : data.stream().filter(clone -> clone.mob() == mob)
                .findFirst().map(CloneData::scope).orElse(CastScope.Captured.NONE);
    }

    private void sendEffects(Player owner, LivingEntity target) {
        long eDuration = (long) (skill.stat(owner, SkillStat.DURATION, skill.getBaseEffectDuration(1)) * 1000);
        championsManager.getEffects().addEffect(target, EffectTypes.BLINDNESS, skill.getBlindnessLevel(), eDuration);
        championsManager.getEffects().addEffect(target, EffectTypes.SLOWNESS, skill.getSlownessLevel(), eDuration);

        if (target instanceof Player player) {
            player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 2.0f, 1.f);
        }

        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 2.0F, 1.0F);
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BELL_USE, 2.0F, 1.0F);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_SHOOT, 2.0F, 1.0F);
    }

    private PlayerDisguise createDisguise(Player player) {
        return new PlayerDisguise(player).setNameVisible(false);
    }

    private void setCloneProperties(Vindicator clone, Player player) {
        final PersistentDataContainer pdc = clone.getPersistentDataContainer();
        pdc.set(CoreNamespaceKeys.OWNER, CustomDataType.UUID, player.getUniqueId());
        pdc.set(CoreNamespaceKeys.PLAYER_SPAWNED, CustomDataType.UUID, player.getUniqueId());
        PlayerInventory playerInventory = player.getInventory();
        clone.setAI(true);
        clone.setHealth(skill.getBaseHealth(1));

        clone.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, 0));

        // Copy player equipment
        clone.getEquipment().clear();
        clone.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
        clone.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
        clone.getEquipment().setLeggings(new ItemStack(Material.NETHERITE_LEGGINGS));
        clone.getEquipment().setBoots(new ItemStack(Material.NETHERITE_BOOTS));
        clone.getEquipment().setItemInMainHand(playerInventory.getItemInMainHand());
    }

    /** Takes a clone out of the world. */
    void removeClone(Vindicator clone) {
        clone.getWorld().spawnParticle(Particle.SQUID_INK, clone.getLocation(), 50, 0.5, 0.5, 0.5, 0.01);
        clone.getWorld().playSound(clone.getLocation(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 2.0F, 1.0F);
        clone.getEquipment().clear();
        // Remove disguise
        DisguiseAPI.undisguiseToAll(clone);
        clone.remove();
    }

    @Nullable
    private Player getCloneOwner(Vindicator clone) {
        if (clone == null) {
            return null;
        }

        if (!clone.getPersistentDataContainer().has(CoreNamespaceKeys.OWNER, CustomDataType.UUID)) {
            return null;
        }

        return Bukkit.getPlayer(Objects.requireNonNull(clone.getPersistentDataContainer().get(CoreNamespaceKeys.OWNER, CustomDataType.UUID)));
    }
}
