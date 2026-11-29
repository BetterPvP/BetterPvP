package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("cherry_sapling")
public class CherrySaplingSkill extends SaplingSkill {

    @Inject
    public CherrySaplingSkill() {
        super("Cherry Sapling");
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.CHERRY_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Cherry";
    }
}