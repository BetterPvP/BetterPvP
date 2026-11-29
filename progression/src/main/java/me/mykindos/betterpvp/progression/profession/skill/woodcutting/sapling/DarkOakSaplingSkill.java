package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("dark_oak_sapling")
public class DarkOakSaplingSkill extends SaplingSkill {

    @Inject
    public DarkOakSaplingSkill() {
        super("Dark Oak Sapling");
    }

    @Override
    public Material getSaplingMaterial() {
        return Material.DARK_OAK_SAPLING;
    }

    @Override
    public String getTreeName() {
        return "Dark Oak";
    }
}