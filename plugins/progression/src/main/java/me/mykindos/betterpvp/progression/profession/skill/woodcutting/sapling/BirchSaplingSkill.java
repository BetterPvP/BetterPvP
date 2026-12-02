package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("birch_sapling")
public class BirchSaplingSkill extends SaplingSkill {

    @Inject
    BirchSaplingSkill(ProfessionSkill.Services services) {
        super("Birch Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.BIRCH_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Birch";
    }
}
