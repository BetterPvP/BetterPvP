package me.mykindos.betterpvp.progression.profession.skill.fishing.attributes;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.progression.profession.skill.IProfessionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;

@NodeId("bait_radius")
public class BaitRadiusAttribute implements IProfessionAttribute {

    @Inject
    BaitRadiusAttribute() {
    }
    @Override
    public String getName() {
        return "Bait radius";
    }

    @Override
    public String getOperation() {
        return "%";
    }

    @Override
    public double getDisplayValue(double value) {
        return value * 100;
    }
}
