package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("mangrove_sapling")
public class MangroveSaplingSkill extends SaplingSkill {

    @Inject
    MangroveSaplingSkill(ProfessionSkill.Services services) {
        super("Mangrove Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.MANGROVE_PROPAGULE;
    }

    @Override
    public String getTreeName() {
        return "Mangrove";
    }
}