package me.mykindos.betterpvp.champions.champions.builds;

import lombok.AllArgsConstructor;
import lombok.Data;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

@AllArgsConstructor
@Data
public class BuildSkill {

    private final Skill skill;
    private int level;

    public String getString() {

        return skill == null ? "" : skill.getName() + " " + getLevel();
    }

    public Component getComponent() {
        return getComponent(false);
    }

    public Component getComponent(boolean boosted) {
        return getComponent(boosted ? 1 : 0);
    }

    /**
     * @param bonusLevels the levels added on top of the build's, such as a booster weapon's or level augments'
     * @return {@code Name (level)} with the bonus levels added, empty if no skill is slotted
     */
    public Component getComponent(int bonusLevels) {
        if (skill == null) {
            return Component.empty();
        }
        final int displayLevel = getLevel() + bonusLevels;
        return Component.empty()
                .append(skill.getDisplayName().color(NamedTextColor.YELLOW))
                .append(Component.text(" ("))
                .append(Component.text(displayLevel, NamedTextColor.GREEN))
                .append(Component.text(")"));
    }

    public BuildSkill copy() {
        return new BuildSkill(getSkill(), getLevel());
    }
}
