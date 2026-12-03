package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.BlockTossObject;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.AREA})
public class BlockToss extends ChargeSkill implements Listener, InteractSkill, CooldownSkill, DamageSkill {

    private final WeakHashMap<Player, BoulderChargeData> chargingMap = new WeakHashMap<>();
    private final WeakHashMap<Player, List<BlockTossObject>> boulders = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;
    private final DisplayObject<Component> actionBarComponent = ChargeData.getActionBar(this,
            chargingMap,
            gamer -> true);

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseSpeed;
    private double speedIncreasePerLevel;
    private double size;
    private double sizePerLevel;
    private double hitBoxSize;

    @Inject
    BlockToss(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Block Toss";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component charge = getValueComponent(this::getChargePerSecond, level, 100, 2, "%");
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.mage.block-toss.description",
                damage,
                charge,
                cooldown
        );
    }

    private double getRadius(int level) {
        return baseRadius + radiusIncreasePerLevel * (level - 1);
    }

    private double getDamage(int level) {
        return baseDamage + (level - 1) * damageIncreasePerLevel;
    }

    private double getSpeed(int level) {
        return baseSpeed + (level - 1) * speedIncreasePerLevel;
    }

    private double getSize(int level) {
        return level * sizePerLevel;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1d) * cooldownDecreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
        List<BlockTossObject> toDespawn = boulders.remove(player);
        if (toDespawn != null) {
            toDespawn.forEach(BlockTossObject::despawn);
        }
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return !chargingMap.containsKey(gamer.getPlayer()) && isHolding(gamer.getPlayer());
    }

    @Override
    public boolean activate(Player player, int level) {
        final Location feetLocation = player.getLocation();

        // Clone the blocks under the player to add realism
        final List<BlockData> clonedBlocks = new ArrayList<>();
        for (double x = -baseRadius; x < baseRadius; x++) {
            for (double z = -baseRadius; z < baseRadius; z++) {
                final Block block = feetLocation.clone().add(x, -1.0, z).getBlock();
                if (BlockKinds.solid(block)) {
                    clonedBlocks.add(block.getBlockData());
                }
            }
        }

        if (clonedBlocks.isEmpty()) {
            clonedBlocks.add(Bukkit.createBlockData(Material.DIRT));
            clonedBlocks.add(Bukkit.createBlockData(Material.COBBLESTONE));
            clonedBlocks.add(Bukkit.createBlockData(Material.STONE));
        }

        if (chargingMap.containsKey(player)) {
            return false;
        }

        final BlockTossObject boulder = new BlockTossObject(clonedBlocks, this, player, damageEventProcessor);
        boulder.spawn(size);

        final BoulderChargeData chargeData = new BoulderChargeData((float) getChargePerSecond(level), boulder);
        chargingMap.put(player, chargeData);
        boulders.computeIfAbsent(player, key -> new ArrayList<>()).add(boulder);
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 2.0, Double.class);
        baseRadius = getConfig("baseRadius", 3.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        baseSpeed = getConfig("baseSpeed", 1.4, Double.class);
        speedIncreasePerLevel = getConfig("speedIncreasePerLevel", 0.1, Double.class);
        size = getConfig("size", 0.6, Double.class);
        sizePerLevel = getConfig("sizePerLevel", 0.2, Double.class);
        hitBoxSize = getConfig("hitBoxSize", 1.0, Double.class);
    }

    @Override
    @UpdateEvent
    public void updateCharge() {
        // Charge check
        Iterator<Player> iterator = chargingMap.keySet().iterator();
        while (iterator.hasNext()) {
            Player player = iterator.next();
            BoulderChargeData chargeData = chargingMap.get(player);
            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }

            // Remove if they no longer have the skill
            int level = getLevel(player);
            if (level <= 0) {
                iterator.remove();
                continue;
            }

            // Check if they still are blocking and charge
            if (isHolding(player) && player.isHandRaised()) {
                chargeData.tick();
                chargeData.tickSound(player);

                if (chargeData.getCharge() < 1) {
                    chargeData.boulder.setSize(chargeData.boulder.getSize() + getSize(level) / 20);
                }
                continue;
            }

            iterator.remove();
            final float charge = chargeData.getCharge(); // 0 -> 1
            chargeData.boulder.throwBoulder(getSpeed(level) * charge, getRadius(level), getDamage(level) * charge);
        }
    }

    @Override
    public boolean isDelayedSkill() {
        return true;
    }

    @Override
    public boolean isUsingSkill(final @NotNull Player player) {
        if (charging.containsKey(player)) return true;
        if (player.isHandRaised()) return true;

        // if any boulder exists and is still in-flight/valid, consider skill still used
        final @Nullable List<BlockTossObject> list = boulders.get(player);
        if (list == null || list.isEmpty()) return false;

        for (final BlockTossObject boulder : list) {
            if (boulder == null) continue;
            if (!boulder.isThrown()) {
                // not thrown yet
                return true;
            }

            final @Nullable Arrow ref = boulder.getReferenceEntity();
            if (ref != null && ref.isValid()) {  // still flying
                return true;
            }
        }

        // no active charge and no valid thrown boulder -> not using
        return false;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow) || !(arrow.getShooter() instanceof Player player)) {
            return;
        }

        final List<BlockTossObject> boulderList = boulders.get(player);
        if (boulderList == null) {
            return;
        }

        for (BlockTossObject boulder : boulderList) {
            if (arrow.equals(boulder.getReferenceEntity())) {
                boulder.impact(player);
                break;
            }
        }

        event.setCancelled(true);
        arrow.remove();
    }

    @UpdateEvent
    public void collisionCheck() {
        final Iterator<Map.Entry<Player, List<BlockTossObject>>> iterator = boulders.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<Player, List<BlockTossObject>> entry = iterator.next();
            final Player caster = entry.getKey();

            final ListIterator<BlockTossObject> boulderEntries = entry.getValue().listIterator();
            while (boulderEntries.hasNext()) {
                final BlockTossObject boulder = boulderEntries.next();
                if (boulder.isThrown() && UtilTime.elapsed(boulder.getCastTime(), 10_000)) { // expire after 10 secs
                    boulderEntries.remove();
                    boulder.despawn();
                    continue;
                }

                final Arrow referenceEntity = boulder.getReferenceEntity();
                if (boulder.isImpacted()) {
                    if (boulder.getImpactTicks() > 30) {
                        boulder.despawn();
                        boulderEntries.remove();
                        continue;
                    }
                } else if (boulder.isThrown()) {
                    final List<Entity> nearby = referenceEntity.getNearbyEntities(hitBoxSize, hitBoxSize, hitBoxSize);
                    nearby.remove(caster);
                    nearby.removeIf(entity -> !(entity instanceof LivingEntity) ||
                            entity instanceof ArmorStand ||
                            (entity instanceof HumanEntity humanEntity && humanEntity.getGameMode() == GameMode.SPECTATOR));
                    if (!nearby.isEmpty() || !referenceEntity.getLocation().getBlock().isPassable()) {
                        boulder.impact(caster);
                    }
                }

                boulder.tick();
            }

            if (entry.getValue().isEmpty()) {
                iterator.remove();
            }
        }
    }

    @Getter
    private static class BoulderChargeData extends ChargeData {

        private final BlockTossObject boulder;

        public BoulderChargeData(float chargePerSecond, BlockTossObject boulder) {
            super(chargePerSecond);
            this.boulder = boulder;
        }
    }

}
