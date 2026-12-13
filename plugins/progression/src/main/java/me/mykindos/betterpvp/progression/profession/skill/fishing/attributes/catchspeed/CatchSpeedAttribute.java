package me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchspeed;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.progression.profession.skill.IProfessionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.NodeId;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.entity.Player;

@Singleton
@NodeId("catch_speed")
public class CatchSpeedAttribute implements IProfessionAttribute {

    private final ProfessionProfileManager profileManager;

    @Inject
    public CatchSpeedAttribute(ProfessionProfileManager profileManager) {
        this.profileManager = profileManager;
    }

    @Override
    public String getName() {
        return "Catch speed";
    }

    @Override
    public String getDescription() {
        return "increased catch speed";
    }

    @Override
    public String getOperation() {
        return "%";
    }

    @Override
    public double getDisplayValue(double value) {
        return value * 100.0;
    }

    public double getCatchSpeedBonus(Player player) {
        return IProfessionAttribute.computeValue(player, "Fishing", this, profileManager);
    }
}
