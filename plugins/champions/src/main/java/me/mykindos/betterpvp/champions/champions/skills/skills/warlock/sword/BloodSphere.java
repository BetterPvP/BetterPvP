package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BloodSphereProjectile;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.TeamSkill;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.AREA})
public class BloodSphere extends Skill implements CooldownSkill, InteractSkill, Listener, HealthSkill, DamageSkill, OffensiveSkill, TeamSkill {

    private final WeakHashMap<Player, BloodSphereProjectile> projectiles = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    private float growthPerSecond;
    private float growthPerSecondIncreasePerLevel;
    private double expireSeconds;
    private double expireSecondsIncreasePerLevel;
    private double applyRadius;
    private double applyRadiusIncreasePerLevel;
    private double passiveTravelSpeed;
    private double applyTravelSpeed;
    private double damagePerSecond;
    private double damageIncreasePerLevel;
    private double regenPerSecond;
    private double regenIncreasePerLevel;
    private double impactHealthMultiplier;
    private double impactHealthMultiplierIncreasePerLevel;
    private double healthSeconds;
    private double mobHealthModifier;

    @Inject
    BloodSphere(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public Component[] getDescription(int level) {
        Component damagePerSec = getValueComponent(SkillStat.DAMAGE, this::getDamagePerSecond, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component maxHealthPerSec = getValueComponent(this::getMaxHealthPerSecond, level);
        Component impactMultiplier = Component.text(String.format("%.0f", getImpactHealthMultiplier(level) * 100), NamedTextColor.GREEN);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.blood-sphere.description", damagePerSec, radius, maxHealthPerSec, impactMultiplier, cooldown);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1) * cooldownDecreasePerLevel;
    }

    @Override
    public String getName() {
        return "Blood Sphere";
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public boolean displayWhenUsed() {
        return false;
    }

    @Override
    public boolean canUse(Player player) {
        if (projectiles.containsKey(player)) {
            final BloodSphereProjectile projectile = projectiles.get(player);
            if (!projectile.isImpacted()) {
                UtilMessage.message(player, getName(), "champions.skill.warlock.blood-sphere.recalled", getDisplayName().color(NamedTextColor.GREEN));
                projectile.impact();
            }
            return false;
        }

        return true;
    }

    @Override
    public boolean activate(Player player, int level) {
        BloodSphereProjectile projectile = new BloodSphereProjectile(player,
                0.6,
                player.getEyeLocation(),
                (long) ((expireSeconds + (expireSecondsIncreasePerLevel * (level - 1))) * 1000d),
                getGrowthPerSecond(level),
                getMaxHealthPerSecond(level),
                stat(player, SkillStat.DAMAGE, getDamagePerSecond(level)),
                stat(player, SkillStat.RADIUS, getRadius(level)),
                getImpactHealthMultiplier(level),
                passiveTravelSpeed,
                applyTravelSpeed,
                healthSeconds,
                mobHealthModifier,
                this, damageEventProcessor);
        projectile.redirect(player.getLocation().getDirection());
        projectiles.put(player, projectile);
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.used", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        return true;
    }

    private float getGrowthPerSecond(int level) {
        return growthPerSecond + (growthPerSecondIncreasePerLevel * (level - 1));
    }

    private double getImpactHealthMultiplier(int level) {
        return impactHealthMultiplier + (impactHealthMultiplierIncreasePerLevel * (level - 1));
    }

    private double getRadius(int level) {
        return applyRadius + (applyRadiusIncreasePerLevel * (level - 1));
    }

    private double getDamagePerSecond(int level) {
        return damagePerSecond + (damageIncreasePerLevel * (level - 1));
    }

    private double getMaxHealthPerSecond(int level) {
        return regenPerSecond + (regenIncreasePerLevel * (level - 1));
    }

    @UpdateEvent
    public void ticker() {
        final Iterator<Map.Entry<Player, BloodSphereProjectile>> iterator = projectiles.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<Player, BloodSphereProjectile> next = iterator.next();
            // Remove if player is offline
            if (next.getKey() == null || !next.getKey().isOnline()) {
                iterator.remove();
                continue;
            }

            final BloodSphereProjectile projectile = next.getValue();
            projectile.tick();
            if (projectile.isExpired() || projectile.isMarkForRemoval()) {
                iterator.remove();
            }
        }
    }

    @Override
    public void loadSkillConfig() {
        this.growthPerSecond = getConfig("growthPerSecond", 0.25f, Float.class);
        this.growthPerSecondIncreasePerLevel = getConfig("growthPerSecondIncreasePerLevel", 0.1f, Float.class);
        this.expireSeconds = getConfig("expireSeconds", 3.0, Double.class);
        this.expireSecondsIncreasePerLevel = getConfig("expireSecondsIncreasePerLevel", 1.5, Double.class);
        this.applyRadius = getConfig("applyRadius", 3.0, Double.class);
        this.applyRadiusIncreasePerLevel = getConfig("applyRadiusIncreasePerLevel", 0.0, Double.class);
        this.passiveTravelSpeed = getConfig("passiveTravelSpeed", 16.0, Double.class);
        this.applyTravelSpeed = getConfig("applyTravelSpeed", 6.0, Double.class);
        this.damagePerSecond = getConfig("damagePerSecond", 5.0, Double.class);
        this.damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        this.regenPerSecond = getConfig("regenPerSecond", 8.0, Double.class);
        this.regenIncreasePerLevel = getConfig("regenIncreasePerLevel", 1.0, Double.class);
        this.impactHealthMultiplier = getConfig("impactHealthMultiplier", 0.2, Double.class);
        this.impactHealthMultiplierIncreasePerLevel = getConfig("impactHealthMultiplierIncreasePerLevel", 0.1, Double.class);
        this.healthSeconds = getConfig("healthSeconds", 0.5, Double.class);
        this.mobHealthModifier = getConfig("mobHealthModifier", 0.5, Double.class);
    }
}
