package me.mykindos.betterpvp.champions.champions.builds;

import lombok.Data;
import lombok.Value;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
public class RoleBuild {

    /** Skill points every build has to spend. */
    public static final int MAX_POINTS = 12;


    private final long clientId;
    private final UUID clientUUID;
    private final Role role;
    private final int id;

    private boolean active;
    /**
     * The player-chosen name for this build, or null while it is still unnamed.
     */
    @Nullable
    private String name;
    @Nullable
    private BuildSkill swordSkill;
    @Nullable
    private BuildSkill axeSkill;
    @Nullable
    private BuildSkill passiveA, passiveB, global;
    @Nullable
    private BuildSkill bow;
    private int points = MAX_POINTS;
    /**
     * Saved skills this build cannot use right now, such as disabled ones, by slot. They keep their points and are
     * saved unchanged, so the build still has them when the skill comes back.
     */
    private final Map<SkillType, HeldSkill> heldSkills = new EnumMap<>(SkillType.class);

    /**
     * Keeps a saved skill in its slot without using it, and reserves its points.
     *
     * @param value The skill as it is saved, {@code "Name,level"}
     */
    public void holdSkill(SkillType type, String value, int level) {
        heldSkills.put(type, new HeldSkill(value, level));
        points -= level;
    }

    @Nullable
    public HeldSkill getHeldSkill(SkillType type) {
        return heldSkills.get(type);
    }

    /**
     * Drops the skill held in a slot and gives its points back.
     */
    public void releaseHeldSkill(SkillType type) {
        final HeldSkill held = heldSkills.remove(type);
        if (held != null) {
            points += held.getLevel();
        }
    }

    public void addPoint() {
        points++;
    }

    public void takePoint() {
        points--;
    }

    public void takePoints(int points) {
        this.points -= points;
    }

    public List<BuildSkill> getActiveSkills() {
        ArrayList<BuildSkill> skills = new ArrayList<>();
        if (swordSkill != null) {
            skills.add(swordSkill);
        }
        if (axeSkill != null) {
            skills.add(axeSkill);
        }
        if (getBow() != null) {
            skills.add(getBow());
        }
        if (getPassiveA() != null) {
            skills.add(getPassiveA());
        }
        if (getPassiveB() != null) {
            skills.add(getPassiveB());
        }
        if (getGlobal() != null) {
            skills.add(getGlobal());
        }
        return skills;
    }

    public BuildSkill getBuildSkill(SkillType type) {
        return switch (type) {
            case SWORD -> getSwordSkill();
            case AXE -> getAxeSkill();
            case PASSIVE_A -> getPassiveA();
            case BOW -> getBow();
            case GLOBAL -> getGlobal();
            case PASSIVE_B -> getPassiveB();
            case TRAIT -> null; // Traits are innate to the role, not slotted into a build
        };

    }


    public void setSkill(SkillType type, BuildSkill skill) {
        // Choosing a skill for the slot replaces the one being held there
        releaseHeldSkill(type);
        switch (type) {
            case SWORD -> setSwordSkill(skill);
            case AXE -> setAxeSkill(skill);
            case PASSIVE_A -> setPassiveA(skill);
            case BOW -> setBow(skill);
            case GLOBAL -> setGlobal(skill);
            case PASSIVE_B -> setPassiveB(skill);
            case TRAIT -> { /* Traits are innate to the role, not slotted into a build */ }
        }
    }

    public void setSkill(SkillType type, Skill skill, int level) {
        setSkill(type, new BuildSkill(skill, level));
    }

    public void deleteBuild() {
        swordSkill = null;
        axeSkill = null;
        passiveA = null;
        passiveB = null;
        global = null;
        bow = null;
        heldSkills.clear();
        points = MAX_POINTS;

    }

    public Component getBuildSkillComponent(SkillType type) {
        Skill skill;
        BuildSkill buildSkill = null;
        switch (type) {
            case SWORD -> buildSkill = swordSkill;
            case AXE -> buildSkill = axeSkill;
            case PASSIVE_A -> buildSkill = passiveA;
            case BOW -> buildSkill = bow;
            case GLOBAL -> buildSkill = global;
            case PASSIVE_B -> buildSkill = passiveB;
            case TRAIT -> buildSkill = null;
        }
        if (buildSkill == null || buildSkill.getSkill() == null) {
            return Component.empty();
        }
        skill = buildSkill.getSkill();
        Component descriptionComponent = Component.empty()
                .append(skill.getDisplayName().color(NamedTextColor.YELLOW))
                .append(Component.text(" ("))
                .append(Component.text(buildSkill.getLevel(), NamedTextColor.GREEN))
                .append(Component.text(")"));

        for (Component component : skill.getDescription(buildSkill.getLevel())) {
            // Apply default styling if absent
            Component styled = component.colorIfAbsent(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
            descriptionComponent = descriptionComponent.appendNewline().append(styled);
        }
        return buildSkill.getComponent()
                .clickEvent(ClickEvent.runCommand("/skilldescription " + skill.getName().replace(" ", "_") + " " + buildSkill.getLevel()))
                .hoverEvent(HoverEvent.showText(descriptionComponent));
    }

    /**
     * @return The component representation of a build
     */
    public Component getBuildComponent() {
        Component sword = getBuildSkillComponent(SkillType.SWORD);
        Component axe = getBuildSkillComponent(SkillType.AXE);
        Component bow = getBuildSkillComponent(SkillType.BOW);
        Component passivea = getBuildSkillComponent(SkillType.PASSIVE_A);
        Component passiveb = getBuildSkillComponent(SkillType.PASSIVE_B);
        Component global = getBuildSkillComponent(SkillType.GLOBAL);

        Component component = buildSlotLabel("sword").append(sword).appendNewline()
                .append(buildSlotLabel("axe").append(axe).appendNewline())
                .append(buildSlotLabel("bow").append(bow).appendNewline())
                .append(buildSlotLabel("passive-a").append(passivea).appendNewline())
                .append(buildSlotLabel("passive-b").append(passiveb).appendNewline())
                .append(buildSlotLabel("global").append(global));
        return component;
    }

    /**
     * Builds a localized build-slot label like {@code "Sword: "} from {@code champions.build.slot.<slot>}.
     */
    private Component buildSlotLabel(String slot) {
        return Translations.component("champions.build.slot." + slot).color(NamedTextColor.WHITE)
                .append(Component.text(": ", NamedTextColor.WHITE));
    }

    /**
     * Returns true if the role and BuildSkills are all equal
     * @param o the object to check against
     * @return true if this object has the same build
     */
    public boolean buildEquals(Object o) {
        if (super.equals(o)) {
            return true;
        }
        if (!(o instanceof RoleBuild r2)) {
            return false;
        }

        if (this.role != r2.getRole()) {
            return false;
        }

        for (SkillType skillType : SkillType.values()) {
            BuildSkill r1BuildSkill = this.getBuildSkill(skillType);
            BuildSkill r2BuildSkill = r2.getBuildSkill(skillType);

            if (r1BuildSkill == null && r2BuildSkill != null) {
                return false;
            }
            // still must check for null, because 2 null skills are valid
            if (r1BuildSkill != null && (!r1BuildSkill.equals(r2BuildSkill))) {
                return false;
            }
        }
        return true;
    }

    public RoleBuild copy() {
        RoleBuild other = new RoleBuild(clientId, clientUUID, role, id);
        other.setName(getName());
        other.setSwordSkill(getSwordSkill() != null ? getSwordSkill().copy() : null);
        other.setAxeSkill(getAxeSkill() != null ? getAxeSkill().copy() : null);
        other.setBow(getBow() != null ? getBow().copy() : null);
        other.setPassiveA(getPassiveA() != null ? getPassiveA().copy() : null);
        other.setPassiveB(getPassiveB() != null ? getPassiveB().copy() : null);
        other.setGlobal(getGlobal() != null ? getGlobal().copy() : null);
        other.heldSkills.putAll(heldSkills);
        return other;
    }

    /**
     * A saved skill a build holds without using it.
     */
    @Value
    public static class HeldSkill {
        String value;
        int level;
    }
}
