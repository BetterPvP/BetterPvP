package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("pale_oak_sapling")
public class PaleOakSaplingSkill extends SaplingSkill {

    @Inject
    PaleOakSaplingSkill(ProfessionSkill.Services services) {
        super("Pale Oak Sapling", services);
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.PALE_OAK_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Pale Oak";
    }
}