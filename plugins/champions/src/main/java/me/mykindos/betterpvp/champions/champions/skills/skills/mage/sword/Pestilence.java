package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.PestilenceProjectile;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;

import java.util.Iterator;
import java.util.WeakHashMap;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Slf4j
@Singleton
@SkillTags(SkillTag.PROJECTILE)
public class Pestilence extends ChannelSkill implements InteractSkill, CooldownSkill, EnergyChannelSkill, CrowdControlSkill, OffensiveSkill, DebuffSkill {

    private final WeakHashMap<Player, ChargeData> charging = new WeakHashMap<>();
    private final WeakHashMap<Player, PestilenceProjectile> projectiles = new WeakHashMap<>();
    private final DisplayObject<Component> actionBarComponent = ChargeData.getActionBar(this, charging);

    private final EffectManager effectManager;
    private double weaknessDuration;
    private int weaknessLevel;
    private double weaknessDurationIncreasePerLevel;
    private double speed;
    private double radius;
    private double radiusIncreasePerLevel;
    private double hitboxSize;
    private double expirySeconds;

    @Inject
    Pestilence(Champions champions, ChampionsManager championsManager, EffectManager effectManager) {
        super(champions, championsManager);
        this.effectManager = effectManager;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public String getName() {
        return "Pestilence";
    }

    @Override
    public Component[] getDescription(int level) {
        Component weaknessDuration = getValueComponent(this::getWeaknessDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergyPerSecond, level);
        Component pestilence = Translations.component("champions.skill.mage.pestilence.name").color(NamedTextColor.WHITE);
        Component weakness = Translations.component("champions.skill.effect.weakness",
                Component.text(UtilFormat.getRomanNumeral(getWeaknessLevel(level)))).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.pestilence.description", weaknessDuration, cooldown, energy, pestilence, weakness);
    }

    public double getWeaknessDuration(int level) {
        return weaknessDuration + ((level - 1) * weaknessDurationIncreasePerLevel);
    }

    private float getEnergyPerSecond(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);
    }

    public double getSpeed(int level) {
        return speed;
    }

    public int getWeaknessLevel(int level) {
        return weaknessLevel;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @UpdateEvent
    public void updatePestilence() {
        final Iterator<Player> iterator = charging.keySet().iterator();
        while (iterator.hasNext()) {
            final Player player = iterator.next();
            final ChargeData data = charging.get(player);
            if (player == null || !player.isValid()) {
                iterator.remove();
                continue;
            }

            // Remove if they no longer have the skill
            final int level = getLevel(player);
            if (level <= 0) {
                iterator.remove();
                continue;
            }

            // Check if they still are blocking and charge
            if (isHolding(player) && player.isHandRaised() && championsManager.getEnergy().use(player, getName(), (float) stat(player, SkillStat.ENERGY, getEnergyPerSecond(level)) / 20, true)) {
                data.tickSound(player);
                data.tick();
                continue;
            }

            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.used", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            shoot(player, data, level);
            iterator.remove();
        }

        final Iterator<Player> projectilesIterator = projectiles.keySet().iterator();
        while (projectilesIterator.hasNext()) {
            final Player player = projectilesIterator.next();
            if (player == null || !player.isValid()) {
                projectilesIterator.remove();
                continue;
            }

            final PestilenceProjectile projectile = projectiles.get(player);
            if (projectile == null || projectile.isMarkForRemoval() || projectile.isExpired()) {
                projectilesIterator.remove();
                continue;
            }

            projectile.tick();
        }
    }

    private void shoot(Player player, ChargeData data, int level) {
        new SoundEffect(Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.7F).play(player.getEyeLocation());

        final PestilenceProjectile projectile = new PestilenceProjectile(
                player,
                hitboxSize,
                player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(1.0)),
                (long) (expirySeconds * 1000),
                effectManager,
                getRadius(level),
                getWeaknessDuration(level),
                getWeaknessLevel(level)
        );
        final double speed = Math.max(getSpeed(level) * 0.1, getSpeed(level) * data.getCharge());
        projectile.redirect(player.getEyeLocation().getDirection().multiply(speed));
        projectiles.put(player, projectile);

        championsManager.getCooldowns().removeCooldown(player, getName(), true);
        championsManager.getCooldowns().use(player,
                getName(),
                getCooldown(player, level),
                showCooldownFinished(),
                true,
                isCancellable(),
                this::shouldDisplayActionBar);
    }

    @Override
    public boolean activate(Player player, int level) {
        charging.put(player, new ChargeData((float) (0.1 + (level - 1) * 0.05) * 5));
        return true;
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
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        weaknessDuration = getConfig("weaknessDuration", 3.0, Double.class);
        weaknessDurationIncreasePerLevel = getConfig("weaknessDurationIncreasePerLevel", 0.5, Double.class);
        weaknessLevel = getConfig("weaknessLevel", 1, Integer.class);
        speed = getConfig("speed", 1.0, Double.class);
        radius = getConfig("radius", 8.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.7, Double.class);
        expirySeconds = getConfig("expirySeconds", 2.0, Double.class);
    }

    @Override
    public float getBaseEnergy(int level) {
        return energy;
    }
}

