package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Soul Bonds: its config, description and on/off state. What it does is {@link SoulBondsInteraction}.
 */
@Singleton
@SkillTags({SkillTag.HEALTH, SkillTag.TEAM})
public class SoulBonds extends Skill implements EnergySkill, ActiveToggledSkill {

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseHealCooldown;
    private double healCooldownDecreasePerLevel;
    private double baseHealSpeed;
    private double healSpeedIncreasePerLevel;
    private double baseHealMultiplier;
    private double healMultiplierIncreasePerLevel;
    private double baseHealOnHit;
    private double healOnHitIncreasePerLevel;
    private double baseReceiveMultiplier;
    private double receiveMultiplierIncreasePerLevel;

    /** Whether the bond is on, per warlock. Dropped on death and quit, which turns it off. */
    static final ActorKey<Boolean> ACTIVE = ActorKey.of("soul_bonds:active");

    private final ActorStateStore state;

    @Inject
    SoulBonds(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Soul Bonds";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component healSpeed = getValueComponent(this::getHealSpeed, level);
        Component receiveMultiplier = Component.text(String.format("%.0f", getReceiveMultiplier(level) * 100), NamedTextColor.GREEN);
        Component healOnHit = getValueComponent(this::getHealOnHit, level);
        Component energyStart = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energyPerSec = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        return Translations.componentLines("champions.skill.warlock.soul-bonds.description", radius, healSpeed, receiveMultiplier, healOnHit, energyStart, energyPerSec);
    }

    public double getRadius(int level) {
        return baseRadius + ((level-1) * radiusIncreasePerLevel);
    }

    public double getHealSpeed(int level) {
        return baseHealSpeed + ((level - 1) * healSpeedIncreasePerLevel);
    }
    public double getHealMultiplier(int level) {
        return baseHealMultiplier + ((level - 1) * healMultiplierIncreasePerLevel);
    }

    public double getHealOnHit(int level) {
        return baseHealOnHit + ((level - 1) * healOnHitIncreasePerLevel);
    }

    public double getReceiveMultiplier(int level) {
        return baseReceiveMultiplier + ((level - 1) * receiveMultiplierIncreasePerLevel);
    }

    public float getEnergyStartCost(int level) {
        // Never below a tenth of the level 1 cost, since levels have no cap
        return (float) Math.max(energyStartCost - ((level - 1) * energyStartCostDecreasePerLevel), energyStartCost * 0.1);
    }

    boolean isActive(Player player) {
        return state.get(player.getUniqueId(), ACTIVE).isPresent();
    }

    /** Turns the bond off, with a reason if there is one. */
    void cancel(Player player, @Nullable String reason) {
        if (state.remove(player.getUniqueId(), ACTIVE).isEmpty()) {
            return;
        }
        if (reason == null) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.toggle.off", getDisplayName(), Translations.component("champions.skill.toggle.off-label").color(NamedTextColor.RED));
        } else {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.toggle.off-reason", getDisplayName(), Translations.component("champions.skill.toggle.off-label").color(NamedTextColor.RED), Component.text(reason, NamedTextColor.YELLOW));
        }
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        cancel(player, null);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 5.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);

        baseHealCooldown = getConfig("baseHealCooldown", 2.0, Double.class);
        healCooldownDecreasePerLevel = getConfig("healCooldownDecreasePerLevel", 0.0, Double.class);

        baseHealSpeed = getConfig("baseHealSpeed", 0.3, Double.class);
        healSpeedIncreasePerLevel = getConfig("healSpeedIncreasePerLevel", 0.0, Double.class);

        baseHealMultiplier = getConfig("baseHealMultiplier", 0.25, Double.class);
        healMultiplierIncreasePerLevel = getConfig("healMultiplierIncreasePerLevel", 0.0, Double.class);

        baseHealOnHit = getConfig("baseHealOnHit", 1.0, Double.class);
        healOnHitIncreasePerLevel = getConfig("healOnHitIncreasePerLevel", 0.5, Double.class);

        baseReceiveMultiplier = getConfig("baseReceiveMultiplier", 1.2, Double.class);
        receiveMultiplierIncreasePerLevel = getConfig("receiveMultiplierIncreasePerLevel", 0.0, Double.class);
    }
}
