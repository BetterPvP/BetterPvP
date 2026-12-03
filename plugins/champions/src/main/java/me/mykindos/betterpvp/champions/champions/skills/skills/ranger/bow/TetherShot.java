package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class TetherShot extends PrepareArrowSkill implements InteractSkill, CooldownSkill, Listener {

    private final Map<UUID, Arrow> tetherArrows = new HashMap<>();
    private final Map<UUID, Map<LivingEntity, Bat>> tetherCenters = new HashMap<>();
    private final Map<UUID, List<LivingEntity>> tetheredEnemies = new HashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double radius;
    private double escapeDistance;
    private double damageIncreasePerLevel;
    private double damage;
    private double slowDuration;

    private double slowDurationIncreasePerLevel;

    @Inject
    TetherShot(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Tether Shot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(this::getRadius, level);
        Component duration = getValueComponent(this::getDuration, level);
        Component damage = getValueComponent(this::getDamage, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slowing = Translations.component("champions.skill.effect.slowing.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.tether-shot.description", radius, duration, damage, slowDuration, cooldown, slowing);
    }

    public double getDuration(int level) {
        return baseDuration + (durationIncreasePerLevel * (level - 1));
    }

    public double getRadius(int level){
        return radius;
    }

    public double getSlowDuration(int level){
        return slowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getEscapeDistance() {
        return escapeDistance;
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    @Override
    public boolean canUse(Player player) {
        boolean use = super.canUse(player);
        if (championsManager.getEffects().hasEffect(player, EffectTypes.PROTECTION)) {
            UtilMessage.message(player, "core.prefix.protection", "champions.skill.protection");
            return false;
        }
        return use;
    }

    @Override
    public boolean activate(Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        active.add(player.getUniqueId());
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onArrowHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!hasSkill(player)) return;
        if (!tetherArrows.containsValue(arrow)) return;

        int level = getLevel(player);

        if (event.getHitBlock() != null) {
            Location arrowLocation = arrow.getLocation();
            player.getWorld().playSound(arrowLocation, Sound.ITEM_MACE_SMASH_AIR, 2.0F, 2.0F);
            doTether(player, arrowLocation, level);

        } else if (event.getHitEntity() != null) {
            Entity hitEntity = event.getHitEntity();
            doTether(player, hitEntity.getLocation(), level);
            player.getWorld().playSound(arrow.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 2.0F, 2.0F);
        }

        tetherArrows.remove(player.getUniqueId());
        arrow.remove();
    }


    @Override
    public void processEntityShootBowEvent(EntityShootBowEvent event, Player player, int level, Arrow arrow) {
        tetherArrows.put(player.getUniqueId(), arrow);
    }

    @Override
    public void onHit(Player damager, LivingEntity target, int level) {
        //ignore
    }

    public void doTether(Player player, Location arrowLocation, int level) {
        cleanupTether(player.getUniqueId());

        List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(player, arrowLocation, getRadius(level));

        enemies.removeIf(enemy -> championsManager.getEffects().hasEffect(enemy, EffectTypes.PROTECTION));

        Map<LivingEntity, Bat> enemyBats = new WeakHashMap<>();

        for (LivingEntity enemy : enemies) {

            if (enemy instanceof Bat && enemy.hasMetadata("isTetherBat")) {
                continue;
            }

            Bat bat = arrowLocation.getWorld().spawn(arrowLocation, Bat.class, b -> {
                b.setInvisible(true);
                b.setInvulnerable(true);
                b.setAI(false);
                b.setSilent(true);
                b.setMetadata("isTetherBat", new FixedMetadataValue(champions, true));
            });

            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.ranger.tether-shot.tethered", Component.text(enemy.getName(), NamedTextColor.YELLOW));
            UtilMessage.message(enemy, getClassType().getDisplayName(), "champions.skill.ranger.tether-shot.tethered-by", Component.text(player.getName(), NamedTextColor.YELLOW));

            bat.setLeashHolder(enemy);

            enemyBats.put(enemy, bat);
        }

        tetherCenters.put(player.getUniqueId(), enemyBats);
        tetheredEnemies.put(player.getUniqueId(), enemies);

    }

    private void cleanupTether(UUID playerId) {
        Map<LivingEntity, Bat> enemyBats = tetherCenters.remove(playerId);
        List<LivingEntity> enemies = tetheredEnemies.remove(playerId);

        if (enemyBats != null) {
            for (Bat bat : enemyBats.values()) {
                if (bat != null) {
                    bat.setLeashHolder(null);
                    bat.remove();
                }
            }
        }

        if (enemies != null) {
            enemies.clear();
        }

    }

    @UpdateEvent
    public void spawnParticles() {
        for (Map.Entry<UUID, Map<LivingEntity, Bat>> entry : tetherCenters.entrySet()) {
            Map<LivingEntity, Bat> enemyBats = entry.getValue();
            for (Map.Entry<LivingEntity, Bat> batEntry : new HashMap<>(enemyBats).entrySet()) {
                Bat bat = batEntry.getValue();
                if (bat == null) continue;

                Particle.DustOptions redDust = new Particle.DustOptions(Color.fromRGB(128, 0, 0), 1.5F);
                new ParticleBuilder(Particle.DUST)
                        .location(bat.getLocation().clone().add(0, 0.4, 0))
                        .count(1)
                        .offset(0.0, 0.0, 0.0)
                        .speed(0)
                        .data(redDust)
                        .receivers(60)
                        .spawn();
            }
        }
    }



    @UpdateEvent(delay = 100)
    public void checkTether() {
        Iterator<Map.Entry<UUID, Map<LivingEntity, Bat>>> iterator = tetherCenters.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Map<LivingEntity, Bat>> entry = iterator.next();
            UUID playerId = entry.getKey();
            Player player = Bukkit.getPlayer(playerId);

            if (player == null) {
                iterator.remove();
                tetheredEnemies.remove(playerId);
                continue;
            }

            Map<LivingEntity, Bat> enemyBats = entry.getValue();
            List<LivingEntity> enemies = tetheredEnemies.get(playerId);
            int level = getLevel(player);

            if (enemyBats == null) {
                iterator.remove();
                tetheredEnemies.remove(playerId);
                continue;
            }

            if (enemies == null) {
                iterator.remove();
                tetheredEnemies.remove(playerId);
                continue;
            }

            double maxTicksLived = getDuration(level) * 20;
            boolean tetherExpired = false;

            for (Map.Entry<LivingEntity, Bat> batEntry : new HashMap<>(enemyBats).entrySet()) {
                Bat bat = batEntry.getValue();
                if (bat == null) continue;
                if (bat.getTicksLived() > maxTicksLived) {
                    player.getWorld().playSound(batEntry.getKey(), Sound.ITEM_ARMOR_UNEQUIP_WOLF, 1.0F, 2.0F);
                    bat.setLeashHolder(null);
                    bat.remove();
                    tetherExpired = true;
                    enemyBats.remove(batEntry.getKey());
                }
            }

            if (tetherExpired) {
                if (enemyBats.isEmpty()) {
                    iterator.remove();
                    tetheredEnemies.remove(playerId);
                }
                continue;
            }

            Iterator<LivingEntity> enemyIterator = enemies.iterator();
            while (enemyIterator.hasNext()) {
                LivingEntity enemy = enemyIterator.next();
                Bat bat = enemyBats.get(enemy);

                if (bat == null) {
                    enemyIterator.remove();
                    continue;
                }

                if(!enemy.getWorld().equals(bat.getWorld())) {
                    continue;
                }

                double distance = enemy.getLocation().distance(bat.getLocation());
                double innerRadius = getRadius(level);
                double escapeRange = getEscapeDistance();


                if (distance > innerRadius + escapeRange) {
                    bat.setLeashHolder(null);
                    bat.remove();

                    enemyIterator.remove();
                    enemyBats.remove(enemy);

                    doHitEffects(player, enemy, level);

                } else if (distance > innerRadius) {
                    Vector direction = bat.getLocation().toVector().subtract(enemy.getLocation().toVector()).normalize();
                    double magnitude = Math.min(1.0, (distance - innerRadius) / escapeRange);
                    enemy.setVelocity(direction.multiply(magnitude));
                }
            }

            if (enemyBats.isEmpty()) {
                iterator.remove();
                tetheredEnemies.remove(playerId);
            }
        }
    }

    public void doHitEffects(Player player, LivingEntity enemy, int level){
        DamageEvent cde = new DamageEvent(enemy,
                player,
                null,
                new SkillDamageCause(this).withBukkitCause(PROJECTILE),
                getDamage(level),
                "Tether");
        damageEventProcessor.processDamageEvent(cde);
        championsManager.getEffects().addEffect(enemy, player, EffectTypes.SLOWNESS, 1, (long) (getSlowDuration(level) * 1000));
        player.getWorld().playSound(enemy.getLocation(), Sound.ITEM_ARMOR_UNEQUIP_WOLF, 1.0F, 2.0F);

        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.hit-target", Component.text(enemy.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
        UtilMessage.message(enemy, getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(player.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        cleanUp(entity);
    }

    @EventHandler
    public void onEntityTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        for (Map.Entry<UUID, List<LivingEntity>> entry : tetheredEnemies.entrySet()) {
            List<LivingEntity> enemies = entry.getValue();
            if (enemies.contains(player)) {
                Player caster = Bukkit.getPlayer(entry.getKey());
                if (caster == null) continue;

                Map<LivingEntity, Bat> enemyBats = tetherCenters.get(caster.getUniqueId());
                if (enemyBats == null || enemyBats.isEmpty()) continue;

                Bat bat = enemyBats.get(player);
                if (bat == null) continue;

                double distance = event.getTo().distance(bat.getLocation());

                if (distance > getRadius(getLevel(caster)) + getEscapeDistance()) {
                    doHitEffects(caster, player, getLevel(caster));
                    cleanUp(player);
                }
                break;
            }
        }
    }


    @EventHandler
    public void onPlayerDisconnect(PlayerQuitEvent event){
        Player player = event.getPlayer();
        cleanUp(player);
        UUID playerId = player.getUniqueId();
        tetherCenters.remove(playerId);
        tetheredEnemies.remove(playerId);
        tetherArrows.remove(playerId);
    }

    public void cleanUp(LivingEntity entity){
        UUID playerId = null;

        for (Map.Entry<UUID, List<LivingEntity>> entry : tetheredEnemies.entrySet()) {
            if (entry.getValue().contains(entity)) {
                playerId = entry.getKey();
                break;
            }
        }

        if (playerId != null) {
            Map<LivingEntity, Bat> enemyBats = tetherCenters.get(playerId);
            if (enemyBats != null) {
                Bat bat = enemyBats.remove(entity);
                if (bat != null) {
                    bat.setLeashHolder(null);
                    bat.remove();
                }
            }
        }
    }

    @EventHandler
    public void preventBatDamage(DamageEvent event) {
        if (!(event.getDamagee() instanceof Bat bat)) return;

        if (bat.hasMetadata("isTetherBat")) {
            event.setCancelled(true);
        }
    }

    @UpdateEvent
    public void updateArrowTrail() {
        for (Arrow arrow : tetherArrows.values()) {
            if (arrow == null) continue;
            displayTrail(arrow.getLocation());
        }
    }

    @Override
    public void displayTrail(Location location) {
        new ParticleBuilder(Particle.INFESTED)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    @Override
    public Action[] getActions() {
        return SkillActions.LEFT_CLICK;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 1.5, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        escapeDistance = getConfig("escapeDistance", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        damage = getConfig("damage", 5.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);
        slowDuration = getConfig("slowDuration", 4.0, Double.class);
    }
}