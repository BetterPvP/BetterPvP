package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;

/**
 * Base class for all sapling skills that unlock the ability to plant specific tree types
 */
public abstract class SaplingSkill extends ProfessionSkill {

    protected SaplingSkill(String name, ProfessionSkill.Services services) {
        super(name, services);
    }

    @Override
    public String[] getDescription(int level) {
        return new String[]{
                "Unlocks the ability to plant " + getTreeName() + " saplings"
        };
    }

    @Override
    public net.kyori.adventure.text.Component[] getDescriptionComponents(int level) {
        return me.mykindos.betterpvp.core.locale.Translations.componentLines("progression.skill.sapling.desc",
                net.kyori.adventure.text.Component.text(getTreeName()));
    }

    @Override
    public Material getIcon() {
        return getSaplingMaterial();
    }

    @Override
    public ItemFlag getFlag() {
        return null;
    }

    /**
     * Returns the Material type of the sapling this skill unlocks
     * @return The sapling material
     */
    public abstract Material getSaplingMaterial();

    /**
     * Returns the name of the tree type this skill unlocks
     * @return The tree name
     */
    public abstract String getTreeName();
}
