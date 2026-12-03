package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("acacia_sapling")
public class AcaciaSaplingSkill extends SaplingSkill {

    @Inject
    AcaciaSaplingSkill(ProfessionSkill.Services services) {
        super("Acacia Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.ACACIA_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Acacia";
    }
}