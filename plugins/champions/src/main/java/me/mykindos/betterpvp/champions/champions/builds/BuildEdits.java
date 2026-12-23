package me.mykindos.betterpvp.champions.champions.builds;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillUpdateEvent;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The changes a player can make to their builds, shared by every build menu. Each one fires the build events, so
 * listeners see the same thing whichever menu made the change. Saving the build is left to the caller.
 */
@UtilityClass
public class BuildEdits {

    public static final int MIN_NAME_LENGTH = 3;
    public static final int MAX_NAME_LENGTH = 15;

    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9 ]+");

    /**
     * Makes a build the role's active one.
     *
     * @return false if the player has no such build
     */
    public static boolean equip(Player player, GamerBuilds builds, Role role, int id) {
        final RoleBuild selected = builds.getBuild(role, id).orElse(null);
        if (selected == null) {
            return false;
        }
        // The selected build is one of the role's builds, so the role always has an active one
        final RoleBuild active = Objects.requireNonNull(builds.getActiveBuild(role));
        active.setActive(false);
        selected.setActive(true);
        builds.getActiveBuilds().put(role.getName(), selected);
        UtilServer.callEvent(new ApplyBuildEvent(player, builds, active, selected));
        return true;
    }

    /**
     * Puts a skill into its slot at level 1, or raises it a level, replacing whatever other skill held the slot. A build
     * that spent all its points still fills an empty slot: its highest skill gives up a level for it.
     *
     * @return false if the skill is disabled, already at its max level, or the build has no points left
     */
    public static boolean raise(Player player, RoleBuild build, Skill skill) {
        if (!skill.isEnabled()) {
            return false;
        }
        final RoleBuild previous = build.copy();
        // A skill held in the slot gives way, and its points become free to spend
        build.releaseHeldSkill(skill.getType());
        BuildSkill current = build.getBuildSkill(skill.getType());
        if (current != null && !current.getSkill().equals(skill)) {
            build.setPoints(build.getPoints() + current.getLevel());
            build.setSkill(current.getSkill().getType(), null);
            UtilServer.callEvent(new SkillDequipEvent(player, current, build, previous));
            current = null;
        }
        if (build.getPoints() <= 0 && current == null) {
            freePoint(player, build);
        }
        if (build.getPoints() <= 0 || current != null && current.getLevel() >= skill.getMaxLevel()) {
            return false;
        }
        build.takePoint();
        if (current == null) {
            final BuildSkill added = new BuildSkill(skill, 1);
            build.setSkill(skill.getType(), added);
            UtilServer.callEvent(new SkillEquipEvent(player, added, build, previous));
        } else {
            build.setSkill(skill.getType(), skill, current.getLevel() + 1);
            UtilServer.callEvent(new SkillUpdateEvent(player, current, build, previous));
        }
        return true;
    }

    /** Takes one level off the build's highest skill, unless every skill is at level 1. */
    private static void freePoint(Player player, RoleBuild build) {
        build.getActiveSkills().stream()
                .filter(slotted -> slotted.getLevel() > 1)
                .max(Comparator.comparingInt(BuildSkill::getLevel))
                .ifPresent(highest -> {
                    final RoleBuild previous = build.copy();
                    final Skill skill = highest.getSkill();
                    build.setSkill(skill.getType(), skill, highest.getLevel() - 1);
                    build.setPoints(build.getPoints() + 1);
                    UtilServer.callEvent(new SkillUpdateEvent(player, build.getBuildSkill(skill.getType()), build, previous));
                });
    }

    public static boolean isValidName(String name) {
        return name.length() >= MIN_NAME_LENGTH && name.length() <= MAX_NAME_LENGTH && VALID_NAME.matcher(name).matches();
    }
}
