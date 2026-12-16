package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;


import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.RecallData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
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
 * Recall: its config, description and trail. What it does is {@link RecallInteraction}, on a weapon drop. A player's
 * trail is kept in the actor scope from when they equip it until they unequip it or quit; it survives death, as it
 * always did. It was a {@code CooldownToggleSkill}; it keeps that cooldown's action bar and priority.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.HEALTH})
public class Recall extends Skill implements CooldownSkill, ToggledSkill {

    public static final long MARKER_MILLIS = 200;

    /** Where the player has been lately, while they have Recall equipped. */
    static final ActorKey<RecallData> TRAIL = ActorKey.keptOnDeath("recall:trail");

    private final ActorStateStore state;

    private double percentHealthRecovered;
    private double duration;

    private double durationIncreasePerLevel;

    @Inject
    Recall(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Recall";
    }

    public double getDuration(int level) {
        return duration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component health = getValueComponent(this::getPercentHealthRecovered, level, 100, 0, "%");
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.recall.description",
                duration,
                health,
                cooldown
        );
    }

    double getPercentHealthRecovered(int level) {
        return percentHealthRecovered;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        state.set(player.getUniqueId(), TRAIL, new RecallData());
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), TRAIL);
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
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
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1d) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig(){
        percentHealthRecovered = getConfig("percentHealthRecovered", 0.20, Double.class);
        duration = getConfig("duration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
    }
}
