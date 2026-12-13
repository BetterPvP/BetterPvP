package me.mykindos.betterpvp.progression;

import me.mykindos.betterpvp.progression.item.ProgressionFishBootstrap;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher.ForestFlourisher;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;

/**
 * The Progression services other plugins may use. A plugin's Dagger component takes this rather than
 * {@link ProgressionComponent}, because Dagger won't let one singleton component depend on another.
 */
public interface ProgressionServices {

    ProgressionFishBootstrap fishBootstrap();

    ProfessionProfileManager professionProfileManager();

    ProfessionNodeManager professionNodeManager();

    FishingHandler fishingHandler();

    MiningHandler miningHandler();

    WoodcuttingHandler woodcuttingHandler();

    ForestFlourisher forestFlourisher();

}
