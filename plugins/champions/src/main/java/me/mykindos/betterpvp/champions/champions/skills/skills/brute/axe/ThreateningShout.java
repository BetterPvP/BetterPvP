package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.ThreateningShoutData;
import me.mykindos.betterpvp.champions.champions.skills.types.AreaOfEffectSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@Singleton

public class ThreateningShout extends Skill implements Listener, InteractSkill, CooldownSkill, DebuffSkill, AreaOfEffectSkill, OffensiveSkill {

    private double radius;
    private double baseDuration;
    private double durationIncreasePerLevel;
    private int vulnerabilityStrength;
    private int distance;
    private int tickDelay;
    private double damage;
    private double damageIncreasePerLevel;
    private double startDistance;
    private final Map<Player, ThreateningShoutData> playerDataMap;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    ThreateningShout(Champions champions, ChampionsManager championsManager,
                     DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
        playerDataMap = new WeakHashMap<>();
    }

    @Override
    public String getName() {
        return "Threatening Shout";
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
    }

    @Override
    public Component[] getDescription(int level) {
        Component vul = Component.text(
                UtilFormat.getRomanNumeral(vulnerabilityStrength),
                NamedTextColor.YELLOW
        );
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component[] components = Translations.componentLines(
                "champions.skill.brute.threatening-shout.description",
                vul,
                duration,
                damage,
                cooldown
        );
        Component vulnerabilityDetail = Translations.component("champions.skill.effect.vulnerability",
                Component.text(UtilFormat.getRomanNumeral(vulnerabilityStrength))).color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.effect.vulnerability.detail",
                vulnerabilityDetail,
                Component.text(String.valueOf(vulnerabilityStrength * 10), NamedTextColor.GREEN)
        );
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0F, 2.0F);

        Location start = player.getEyeLocation().add(player.getEyeLocation().getDirection().normalize().multiply(startDistance));
        List<Location> points = new ArrayList<>();

        for (int i = 0; i < distance; i++) {
            Location point = start.clone().add(start.getDirection().normalize().multiply(i * 1.0));
            Block targetBlock = point.getBlock();
            if (!BlockKinds.airFoliage(targetBlock)) {
                break;
            }
            points.add(point);
        }

        ThreateningShoutData data = new ThreateningShoutData(points, 0, new HashSet<>(), new HashSet<>());
        playerDataMap.put(player, data);
        return true;
    }

    @UpdateEvent
    public void onUpdate() {
        Iterator<Map.Entry<Player, ThreateningShoutData>> iterator = playerDataMap.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<Player, ThreateningShoutData> entry = iterator.next();
            Player player = entry.getKey();
            int level = getLevel(player);
            ThreateningShoutData data = entry.getValue();

            List<Location> points = data.getPoints();
            int currentPointIndex = data.getPointIndex();
            Set<LivingEntity> damagedEntities = data.getDamagedEntities();

            if (points.isEmpty() || currentPointIndex >= points.size()) {
                iterator.remove();
                continue;
            }

            for (int i = 0; i < 2 && currentPointIndex < points.size(); i++) {
                Location point = points.get(currentPointIndex);

                point.getWorld().spawnParticle(Particle.SONIC_BOOM, point, 0, 0, 0, 0, 0);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, point, radius)) {
                            if (!damagedEntities.contains(target)) {
                                damageEventProcessor.processDamageEvent(new DamageEvent(target,
                                        player,
                                        null,
                                        new SkillDamageCause(ThreateningShout.this),
                                        stat(player, SkillStat.DAMAGE, getDamage(level)),
                                        "Threatening Shout"));
                                championsManager.getEffects().addEffect(target, EffectTypes.VULNERABILITY, vulnerabilityStrength, (long) (stat(player, SkillStat.DURATION, getDuration(level)) * 1000L));
                                UtilMessage.message(player, getName(), "champions.skill.hit-target", Component.text(target.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN));
                                damagedEntities.add(target);
                            }
                        }
                    }
                }.runTaskLater(champions, tickDelay);

                currentPointIndex++;
            }

            data.setPointIndex(currentPointIndex);
        }
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        radius = getConfig("radius", 1.5, Double.class);
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        vulnerabilityStrength = getConfig("vulnerabilityStrength", 2, Integer.class);
        tickDelay = getConfig("tickDelay", 12, Integer.class);
        damage = getConfig("damage", 5.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        startDistance = getConfig("startDistance", 1.0, Double.class);
        distance = getConfig("distance", 15, Integer.class);
    }
}
