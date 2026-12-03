package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("spruce_sapling")
public class SpruceSaplingSkill extends SaplingSkill {

    @Inject
    SpruceSaplingSkill(ProfessionSkill.Services services) {
        super("Spruce Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.SPRUCE_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Spruce";
    }
}