package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Leech: its config and description. What it does is {@link LeechInteraction}. Whether a player has it prepared is
 * kept in their actor scope, through death, until their next melee hit or until they unequip it, as
 * {@code PrepareSkill} kept it.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE, SkillTag.HEALTH})
public class Leech extends Skill implements CooldownSkill, PreparedSkill {

    /** Set while the player has Leech prepared and has not spent it on a hit. */
    static final ActorKey<Boolean> PREPARED = ActorKey.keptOnDeath("leech:prepared");

    private final ActorStateStore state;

    private double baseRange;
    private double rangeIncreasePerLevel;
    private double baseLeechedHealth;
    private double leachedHealthIncreasePerLevel;
    private int maximumEnemies;
    private int maximumEnemiesIncreasePerLevel;

    @Inject
    Leech(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Leech";
    }

    @Override
    public Component[] getDescription(int level) {
        Component maximumEnemies = getValueComponent(this::getMaximumEnemies, level);
        Component range = getValueComponent(SkillStat.RANGE, this::getRange, level);
        Component leechedHealth = getValueComponent(SkillStat.DAMAGE, this::getLeechedHealth, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.leech.description", maximumEnemies, range, leechedHealth, cooldown);
    }

    public double getRange(int level) {
        return baseRange + (level - 1) * rangeIncreasePerLevel;
    }

    public double getLeechedHealth(int level) {
        return baseLeechedHealth + (level - 1) * leachedHealthIncreasePerLevel;
    }

    public int getMaximumEnemies(int level) {
        return maximumEnemies + ((level - 1) * maximumEnemiesIncreasePerLevel);
    }

    /**
     * Whether this player has prepared this skill and not yet spent it.
     */
    public boolean isPrepared(Player player) {
        return state.get(player.getUniqueId(), PREPARED).isPresent();
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), PREPARED);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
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
        baseRange = getConfig("baseRange", 6.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 0.5, Double.class);

        baseLeechedHealth = getConfig("baseLeechedHealth", 2.0, Double.class);
        leachedHealthIncreasePerLevel = getConfig("leachedHealthIncreasePerLevel", 0.0, Double.class);

        maximumEnemies = getConfig("maximumEnemies", 2, Integer.class);
        maximumEnemiesIncreasePerLevel = getConfig("maximumEnemiesIncreasePerLevel", 0, Integer.class);
    }
}
