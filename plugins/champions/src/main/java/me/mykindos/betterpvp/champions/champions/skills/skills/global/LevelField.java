package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;


/**
 * Level Field: its config, description and action bar. What it does is {@link LevelFieldInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.OFFENSIVE, SkillTag.DEFENSIVE})
public class LevelField extends Skill implements PassiveSkill {

    private double radius;
    private double radiusIncreasePerLevel;
    private int maxEnemies;
    private int maxEnemiesIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseDamageReduced;
    private double damagedReducedPerLevel;

    /** What the action bar shows for each player tracked with the skill; {@link LevelFieldInteraction} keeps it up to date. */
    private final Map<UUID, Integer> playerNearbyDifferenceMap = new ConcurrentHashMap<>();

    private final PermanentComponent actionBarComponent = new PermanentComponent(gamer -> {
        Player player = gamer.getPlayer();
        if (player == null || getLevel(player) <= 0) {
            return null;
        }

        int level = getLevel(player);
        int totalSquares = getMaxEnemies(level);
        Integer nearbyDifference = playerNearbyDifferenceMap.getOrDefault(player.getUniqueId(), 0);

        int squares;
        NamedTextColor color;
        if (nearbyDifference >= 0) {
            squares = Math.min(nearbyDifference, totalSquares);
            color = NamedTextColor.RED;
        } else {
            squares = Math.min(-nearbyDifference, totalSquares);
            color = NamedTextColor.GREEN;
        }

        return Component.text("")
                .color(NamedTextColor.WHITE)
                .decorate(TextDecoration.BOLD)
                .append(Component.text("\u25A0".repeat(squares)).color(color))
                .append(Component.text("\u25A0".repeat(Math.max(0, totalSquares - squares))).color(NamedTextColor.GRAY));
    });

    @Inject
    LevelField(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Level Field";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component reduction = getValueComponent(this::getDamageReduction, level);
        Component maxEnemies = Component.text(
                String.valueOf(getMaxEnemies(level)),
                NamedTextColor.YELLOW
        );
        Component radius = getValueComponent(this::getRadius, level);
        return Translations.componentLines(
                "champions.skill.global.level-field.description",
                damage,
                reduction,
                maxEnemies,
                radius
        );
    }

    public int getMaxEnemies(int level) {
        return maxEnemies + ((level - 1) * maxEnemiesIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }
    double getDamageReduction(int level) {
        return baseDamageReduced + ((level - 1) * damagedReducedPerLevel);
    }

    @Override
    public Role getClassType() {
        return null;
    }

    @Override
    public SkillType getType() {
        return SkillType.GLOBAL;
    }

    /**
     * @param difference enemies less allies near the player, as the action bar shows it
     */
    void setNearbyDifference(Player player, int difference) {
        playerNearbyDifferenceMap.computeIfPresent(player.getUniqueId(), (id, previous) -> difference);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
        playerNearbyDifferenceMap.remove(player.getUniqueId());
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(1100, actionBarComponent);
        playerNearbyDifferenceMap.put(player.getUniqueId(), 0);

    }

    public void loadSkillConfig() {
        radius = getConfig("radius", 6.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 2.0, Double.class);
        maxEnemies = getConfig("maxEnemies", 2, Integer.class);
        maxEnemiesIncreasePerLevel = getConfig("maxEnemiesIncreasePerLevel", 1, Integer.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseDamageReduced = getConfig("baseDamageReduced", 1.0, Double.class);
        damagedReducedPerLevel = getConfig("damagedReducedPerLevel", 0.0, Double.class);
    }
}
