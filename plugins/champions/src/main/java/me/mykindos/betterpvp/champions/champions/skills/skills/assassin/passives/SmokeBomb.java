package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Smoke Bomb: its config and description. What it does is {@link SmokeBombInteraction}, on a weapon drop. It was a
 * {@code CooldownToggleSkill}; it keeps that cooldown's action bar and priority.
 */
@Singleton
@SkillTags({SkillTag.DEBUFF, SkillTag.DEFENSIVE})
public class SmokeBomb extends Skill implements CooldownSkill, ToggledSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double blindDuration;
    private double blindRadius;
    private boolean allowPickupItems;

    @Inject
    SmokeBomb(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Smoke Bomb";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component radius = getValueComponent(this::getBlindRadius, level);
        Component blindDuration = getValueComponent(this::getBlindDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component vanish = Translations.component("champions.skill.effect.vanish.name").color(NamedTextColor.WHITE);
        Component blindness = Translations.component("champions.skill.effect.blindness.name").color(NamedTextColor.WHITE);
        Component[] components = Translations.componentLines(
                "champions.skill.assassin.smoke-bomb.description",
                duration,
                radius,
                blindDuration,
                cooldown,
                vanish,
                blindness
        );
        Component vanishDetail = Translations.component("champions.skill.effect.vanish.name").color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines("champions.skill.effect.vanish.detail", vanishDetail);
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getBlindRadius(int level) {
        return blindRadius;
    }

    public double getBlindDuration(int level) {
        return blindDuration;
    }

    boolean isAllowPickupItems() {
        return allowPickupItems;
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    /** Shown on the action bar while a sword or axe is held, as a {@code CooldownToggleSkill}'s cooldown is. */
    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        Player player = gamer.getPlayer();
        return player != null && (SkillWeapons.isHolding(player, SkillType.AXE) || SkillWeapons.isHolding(player, SkillType.SWORD));
    }

    @Override
    public int getPriority() {
        return 1001;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        blindDuration = getConfig("blindDuration", 1.75, Double.class);
        blindRadius = getConfig("blindRadius", 4.0, Double.class);
        allowPickupItems = getConfig("allowPickupItems", false, Boolean.class);
    }
}
