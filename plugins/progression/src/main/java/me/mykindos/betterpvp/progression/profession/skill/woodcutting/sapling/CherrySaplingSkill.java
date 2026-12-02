package me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling;

import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import org.bukkit.Material;

@Singleton
@NodeId("cherry_sapling")
public class CherrySaplingSkill extends SaplingSkill {

    @Inject
    CherrySaplingSkill(ProfessionSkill.Services services) {
        super("Cherry Sapling", services);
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