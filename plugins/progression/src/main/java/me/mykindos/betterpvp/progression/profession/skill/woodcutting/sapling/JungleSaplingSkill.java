package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("jungle_sapling")
public class JungleSaplingSkill extends SaplingSkill {

    @Inject
    JungleSaplingSkill(ProfessionSkill.Services services) {
        super("Jungle Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.JUNGLE_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Jungle";
    }
}