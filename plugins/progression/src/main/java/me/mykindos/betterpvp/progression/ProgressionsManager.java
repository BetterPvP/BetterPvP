package me.mykindos.betterpvp.progression;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.progression.profession.IProfession;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;

import java.util.List;

/**
 * Loads each profession's settings when the profession commands first need them.
 */
@Singleton
@CustomLog
public class ProgressionsManager {

    @Inject
    ProgressionsManager(FishingHandler fishingHandler, MiningHandler miningHandler, WoodcuttingHandler woodcuttingHandler) {
        for (IProfession profession : List.of(fishingHandler, miningHandler, woodcuttingHandler)) {
            try {
                profession.loadConfig();
            } catch (Exception e) {
                log.error("Failed to initialize profession handler: " + profession.getName(), e).submit();
            }
        }
    }

}
