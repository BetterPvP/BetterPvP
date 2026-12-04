package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Intimidation: its config and description. What it does is {@link IntimidationInteraction}; unequipping the skill
 * clears the warning it put on the enemies it was watching.
 */
@Singleton
@SkillTags(SkillTag.DEBUFF)
public class Intimidation extends Skill implements PassiveSkill {

    private final ActorStateStore state;
    private int radius;
    @Getter
    private int slownessStrength;

    @Inject
    Intimidation(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Intimidation";
    }

    @Override
    public Component[] getDescription(int level) {
        Component rad = getValueComponent(SkillStat.RADIUS, this::getRadius, level, 0);
        Component slowness = Component.text(
                UtilFormat.getRomanNumeral(slownessStrength),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.brute.intimidation.description",
                rad,
                slowness
        );
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), IntimidationInteraction.WATCHED)
                .ifPresent(watched -> watched.forEach(UtilPlayer::clearWarningEffect));
    }

    public int getRadius(int level) {
        return radius + (level - 1);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        radius = getConfig("radius", 3, Integer.class);
        slownessStrength = getConfig("slownessStrength", 1, Integer.class);
    }
}
