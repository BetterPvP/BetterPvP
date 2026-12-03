package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Data;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.events.EffectClearEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MAGIC;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class Leech extends PrepareSkill implements CooldownSkill, HealthSkill, OffensiveSkill, DamageSkill {

    private final List<LeechData> leechData = new ArrayList<>();
    private final List<LeechData> removeList = new ArrayList<>();
    private final DamageEventProcessor damageEventProcessor;

    private double baseRange;
    private double rangeIncreasePerLevel;
    private double baseLeechedHealth;
    private double leachedHealthIncreasePerLevel;
    private int maximumEnemies;
    private int maximumEnemiesIncreasePerLevel;

    @Inject
    Leech(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }


    @Override
    public String getName() {
        return "Leech";
    }

    @Override
    public Component[] getDescription(int level) {
        Component maximumEnemies = getValueComponent(this::getMaximumEnemies, level);
        Component range = getValueComponent(this::getRange, level);
        Component leechedHealth = getValueComponent(this::getLeechedHealth, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.leech.description", maximumEnemies, range, leechedHealth, cooldown);
    }

    public double getRange(int level) {
        return baseRange + (level - 1) * rangeIncreasePerLevel;
    }

    public double getLeechedHealth(int level) {
        return baseLeechedHealth + (level - 1) * leachedHealthIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }


    @EventHandler
    public void onDamage(DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!active.contains(damager.getUniqueId())) return;

        int level = getLevel(damager);
        if (level > 0) {
            final LivingEntity damagee = Objects.requireNonNull(event.getLivingDamagee());
            leechData.add(new LeechData(damager, damager, damagee));
            chainEnemies(damager, damagee);
            active.remove(damager.getUniqueId());

            championsManager.getCooldowns().removeCooldown(damager, getName(), true);
            championsManager.getCooldowns().use(damager, getName(), getCooldown(damager, level), showCooldownFinished());
        }

    }

    private void chainEnemies(Player player, LivingEntity link) {
        int level = getLevel(player);
        int currentLinked = 0;
        for (var entAData : UtilEntity.getNearbyEntities(player, link.getLocation(), getRange(level), EntityProperty.ENEMY)) {
            if (currentLinked >= getMaximumEnemies(level)) {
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
            if (leech.getLinkedTo().getUniqueId().equals(link.getUniqueId()) || leech.getTarget().getUniqueId().equals(link.getUniqueId())) {
                children.add(leech.getTarget());
                children.add(leech.getLinkedTo());
                removeList.add(leech);
            }
        });

        children.forEach(ent -> {
            leechData.forEach(leech -> {
                if (leech.getLinkedTo().getUniqueId().equals(ent.getUniqueId()) || leech.getTarget().getUniqueId().equals(ent.getUniqueId())) {
                    removeList.add(leech);
                }
            });
        });
    }

    private void breakChain(LeechData leech) {
        leechData.forEach(l -> {
            if (l.getOwner().getUniqueId().equals(leech.getOwner().getUniqueId())) {
                removeList.add(l);
            }
        });
    }

    private boolean isNotLinked(Player player, LivingEntity ent) {
        if (player.equals(ent)) return false;
        for (LeechData leech : leechData) {
            if (leech.owner.equals(player)) {
                if (leech.linkedTo.equals(ent) || leech.target.equals(ent)) {
                    return false;
                }
            }
        }

        return true;
    }


    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {
        active.add(player.getUniqueId());
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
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
            if (leech.getLinkedTo() == null || leech.getTarget() == null || leech.getOwner() == null) {
                removeList.add(leech);
                continue;
            }

            if (leech.getLinkedTo().isDead() || leech.getOwner().isDead() || !leech.getLinkedTo().isValid() || UtilEntity.isRemoved(leech.getLinkedTo())) {
                if (leech.getOwner().isDead()) {
                    breakChain(leech);
                }
                removeList.add(leech);
                continue;
            }
            int level = getLevel(leech.getOwner());
            if (leech.getTarget().getLocation().distance(leech.getLinkedTo().getLocation()) > getRange(level)) {
                if (leech.getLinkedTo().getUniqueId().equals(leech.getOwner().getUniqueId())) {
                    breakChain(leech);
                }
                removeList.add(leech);
            }

        }
    }

    @UpdateEvent(delay = 125)
    public void display() {
        for (LeechData leech : leechData) {
            if (leech.getLinkedTo() == null || leech.getTarget() == null || leech.getOwner() == null) {
                continue;
            }

            Location loc = leech.getLinkedTo().getLocation();
            Vector v = leech.getTarget().getLocation().toVector().subtract(loc.toVector());
            if(!leech.getTarget().getWorld().equals(leech.getLinkedTo().getWorld())) continue;

            double distance = leech.getLinkedTo().getLocation().distance(leech.getTarget().getLocation());
            int level = getLevel(leech.getOwner());
            boolean remove = false;
            if (distance > getRange(level)) continue;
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
            int level = getLevel(leech.getOwner());
            DamageEvent leechDmg = new DamageEvent(leech.getTarget(),
                    leech.getOwner(),
                    null,
                    new SkillDamageCause(this, true).withCategory(MAGIC),
                    getLeechedHealth(level),
                    getName());
            damageEventProcessor.processDamageEvent(leechDmg);
            double actualHeal = UtilEntity.health(leech.getOwner(), getLeechedHealth(level));
            championsManager.getClientManager().search().online(leech.getOwner()).getStatContainer().incrementStat(ClientStat.HEAL_LEECH, actualHeal);
        }
    }

    @EventHandler
    public void removeOnDeath(EntityDeathEvent e) {
        removeLinks(e.getEntity());
    }

    @EventHandler
    public void onEffectClear(EffectClearEvent event) {
        leechData.forEach(leechData -> {
            if (leechData.getTarget().equals(event.getPlayer())) {
                removeList.add(leechData);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeLinks(event.getPlayer());
    }

    public int getMaximumEnemies(int level) {
        return maximumEnemies + ((level - 1) * maximumEnemiesIncreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseRange = getConfig("baseRange", 6.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 0.5, Double.class);

        baseLeechedHealth = getConfig("baseLeechedHealth", 2.0, Double.class);
        leachedHealthIncreasePerLevel = getConfig("leachedHealthIncreasePerLevel", 0.0, Double.class);

        maximumEnemies = getConfig("maximumEnemies", 2, Integer.class);
        maximumEnemiesIncreasePerLevel = getConfig("maximumEnemiesIncreasePerLevel", 0, Integer.class);
    }

    @Data
    private static class LeechData {
        private final Player owner;

        private final LivingEntity linkedTo;
        private final LivingEntity target;

    }


}
