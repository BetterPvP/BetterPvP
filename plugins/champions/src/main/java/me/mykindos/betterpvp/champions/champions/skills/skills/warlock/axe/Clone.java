package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import me.libraryaddict.disguise.DisguiseAPI;
import me.libraryaddict.disguise.disguisetypes.Disguise;
import me.libraryaddict.disguise.disguisetypes.PlayerDisguise;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DefensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.utilities.MobPathfinder;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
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
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

@Singleton
public class Clone extends Skill implements InteractSkill, CooldownSkill, Listener, OffensiveSkill, DebuffSkill, DefensiveSkill, HealthSkill {

    private final WeakHashMap<Player, CloneData> clones = new WeakHashMap<>();

    private double duration;
    private double durationIncreasePerLevel;
    private double baseHealth;

    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;

    private double healthPerEnemyHit;

    private double leapStrength;
    private double effectDuration;
    private int blindnessLevel;
    private int slownessLevel;

    @Inject
    Clone(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Clone";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component baseHealth = getValueComponent(this::getBaseHealth, level);
        Component healthRegen = getValueComponent(this::getHealthRegen, level);
        Component effectDuration = getValueComponent(this::getBaseEffectDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component blindnessII = Translations.component("champions.skill.effect.blindness",
                Component.text("II")).color(NamedTextColor.WHITE);
        Component slownessI = Translations.component("champions.skill.effect.slowness",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component knockback = Translations.component("champions.skill.effect.knockback.name").color(NamedTextColor.WHITE);
        Component hint = Translations.component("champions.skill.label.hint").color(NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.clone.description", duration, baseHealth, healthRegen, effectDuration, cooldown, blindnessII, slownessI, knockback, hint);
    }

    private double getBaseHealth(int level) {
        return baseHealth;
    }

    private double getBaseEffectDuration(int level) {
        return effectDuration;
    }

    private double getHealthRegen(int level) {
        return healthPerEnemyHit;
    }

    public double getDuration(int level) {
        return duration + (durationIncreasePerLevel * (level - 1));
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level - 1) * healthReductionDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {

        if (championsManager.getEffects().hasEffect(player, EffectTypes.PROTECTION)) {
            UtilMessage.message(player, "core.prefix.clone", "champions.skill.protection");
            return false;
        }
        //Check if player already has a clone - mainly to prevent op'd players from spamming clones
        if (clones.containsKey(player)) return false;


        double healthReduction = getHealthReduction(level);
        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        final Disguise disguise = createDisguise(player);
        DisguiseAPI.disguiseNextEntity(disguise); // Apparently fixes a client crash

        final Vindicator clone = (Vindicator) player.getWorld().spawnEntity(player.getLocation(), EntityType.VINDICATOR);

        setCloneProperties(clone, player);

        //leap the clone forward
        final VelocityData velocityData = new VelocityData(clone.getLocation().getDirection(), leapStrength, false, 0.0D, 0.2D, 1.0D, false);
        UtilVelocity.velocity(clone, player, velocityData, VelocityType.CUSTOM);

        //Find nearby enemies relative to the clones location after teleporting
        List<LivingEntity> nearbyEnemies = UtilEntity.getNearbyEnemies(player, clone.getLocation(), 24);
        nearbyEnemies.remove(clone);
        nearbyEnemies.removeIf(entity -> !player.canSee(entity));
        nearbyEnemies.removeIf(entity -> entity instanceof Vindicator c && UtilEntity.getRelation(getCloneOwner(c), player) == EntityProperty.FRIENDLY);

        LivingEntity initTarget = null;
        if (!nearbyEnemies.isEmpty()) {
            //Pick a random nearby enemy
            initTarget = nearbyEnemies.get(UtilMath.randomInt(nearbyEnemies.size()));
        }

        MobPathfinder mobPathfinder = new MobPathfinder(champions, clone, initTarget);
        clones.put(player, new CloneData(clone, mobPathfinder, System.currentTimeMillis()));
        Bukkit.getMobGoals().addGoal(clone, 0, mobPathfinder);
        return true;
    }

    @UpdateEvent(delay = 100)
    public void onUpdate() {
        Iterator<Map.Entry<Player, CloneData>> it = clones.entrySet().iterator();
        while (it.hasNext()) {
            Player player = it.next().getKey();
            Vindicator clone = clones.get(player).getClone();

            if (player == null || !player.isOnline()) {
                it.remove();
                removeClone(clone, player);
                continue;
            }

            if (clone == null) {
                it.remove();
                continue;
            }

            int level = getLevel(player);

            if (level <= 0) {
                it.remove();
                removeClone(clone, player);
                continue;
            }

            if (UtilTime.elapsed(clones.get(player).getDuration(), (long) getDuration(level) * 1000)) {
                it.remove();
                removeClone(clone, player);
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

        //Lock/Switch clone onto player being damaged by its owner.
        if (event.getDamager() instanceof Player damager && clones.containsKey(damager)) {

            if (event.getDamagee() instanceof Vindicator clone && UtilEntity.getRelation(getCloneOwner(clone), damager) == EntityProperty.FRIENDLY) {
                event.setCancelled(true);
                return;
            }

            clones.get(damager).getPathFinder().setTarget(event.getLivingDamagee());
            return;
        }

        if (event.getDamager() instanceof Vindicator clone && !event.isCancelled()) {
            Player cloneOwner = getCloneOwner(clone);
            if (clones.containsKey(cloneOwner)) {

                event.setDamage(0);
                event.addReason(getName());

                StatContainer statContainer = championsManager.getClientManager().search().online(cloneOwner).getStatContainer();

                double actualHeal = UtilEntity.health(cloneOwner, healthPerEnemyHit);
                statContainer.incrementStat(ClientStat.HEAL_CLONE, actualHeal);
                statContainer.incrementStat(ClientStat.CLONE_ATTACK, 1);

                sendEffects(event.getLivingDamagee());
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
        if (event.getEntity() instanceof Vindicator clone && clones.containsKey(getCloneOwner(clone))) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            removeClone(clone, getCloneOwner(clone));
            return;
        }
        if (event.getEntity() instanceof Player player && clones.containsKey(player)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            removeClone(clones.get(player).getClone(), player);
        }
    }

    private void sendEffects(LivingEntity target) {
        long eDuration = (long) (this.effectDuration * 1000);
        championsManager.getEffects().addEffect(target, EffectTypes.BLINDNESS, blindnessLevel, eDuration);
        championsManager.getEffects().addEffect(target, EffectTypes.SLOWNESS, slownessLevel, eDuration);

        if (target instanceof Player player) {
            player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 2.0f, 1.f);
        }

        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 2.0F, 1.0F);
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BELL_USE, 2.0F, 1.0F);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_SHOOT, 2.0F, 1.0F);
    }


    private PlayerDisguise createDisguise(Player player) {
        final PlayerDisguise disguise = new PlayerDisguise(player).setNameVisible(false);
        /*final PlayerWatcher watcher = disguise.getWatcher();
        final PlayerInventory playerInventory = player.getInventory();

        watcher.setHelmet(playerInventory.getHelmet() == null ? ItemStack.of(this.getClassType().getHelmet()) : playerInventory.getHelmet());
        watcher.setChestplate(playerInventory.getChestplate() == null ? ItemStack.of(this.getClassType().getChestplate()) : playerInventory.getChestplate());
        watcher.setLeggings(playerInventory.getLeggings() == null ? ItemStack.of(this.getClassType().getLeggings()) : playerInventory.getLeggings());
        watcher.setBoots(playerInventory.getBoots() == null ? ItemStack.of(this.getClassType().getBoots()) : playerInventory.getBoots());
        watcher.setItemInMainHand(playerInventory.getItemInMainHand());*/

        return disguise;
    }

    private void setCloneProperties(Vindicator clone, Player player) {
        final PersistentDataContainer pdc = clone.getPersistentDataContainer();
        pdc.set(CoreNamespaceKeys.OWNER, CustomDataType.UUID, player.getUniqueId());
        pdc.set(CoreNamespaceKeys.PLAYER_SPAWNED, CustomDataType.UUID, player.getUniqueId());
        PlayerInventory playerInventory = player.getInventory();
        clone.setAI(true);
        clone.setHealth(baseHealth);

        clone.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, 0));

        // Copy player equipment
        clone.getEquipment().clear();
        clone.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
        clone.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
        clone.getEquipment().setLeggings(new ItemStack(Material.NETHERITE_LEGGINGS));
        clone.getEquipment().setBoots(new ItemStack(Material.NETHERITE_BOOTS));
        clone.getEquipment().setItemInMainHand(playerInventory.getItemInMainHand());
    }

    private void removeClone(Vindicator clone, Player player) {
        clone.getWorld().spawnParticle(Particle.SQUID_INK, clone.getLocation(), 50, 0.5, 0.5, 0.5, 0.01);
        clone.getWorld().playSound(clone.getLocation(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 2.0F, 1.0F);
        clone.getEquipment().clear();
        //Remove disguise
        DisguiseAPI.undisguiseToAll(clone);
        clone.remove();
        clones.remove(player);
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

    @Override
    public boolean canUse(Player player) {
        int level = getLevel(player);
        double proposedHealth = player.getHealth() - getHealthReduction(level);

        if (proposedHealth <= 1) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.not-enough-health", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return false;
        }

        return true;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        duration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);

        baseHealthReduction = getConfig("baseHealthReduction", 0.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 0.0, Double.class);

        baseHealth = getConfig("baseHealth", 10.0, Double.class);

        healthPerEnemyHit = getConfig("healthPerEnemyHit", 2.0, Double.class);

        leapStrength = getConfig("leapStrength", 2.0, Double.class);
        blindnessLevel = getConfig("blindnessLevel", 2, Integer.class);
        slownessLevel = getConfig("slownessLevel", 1, Integer.class);
        effectDuration = getConfig("effectDuration", 1.0, Double.class);
    }

    @Getter
    @Setter
    @AllArgsConstructor
    private static class CloneData {
        private final Vindicator clone;
        private final MobPathfinder pathFinder;
        private final long duration;
    }
}
