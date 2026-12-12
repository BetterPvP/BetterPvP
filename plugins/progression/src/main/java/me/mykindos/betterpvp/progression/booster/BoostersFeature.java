package me.mykindos.betterpvp.progression.booster;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.progression.booster.commands.BoosterCommand;
import me.mykindos.betterpvp.progression.booster.item.ProfessionExpBooster;
import me.mykindos.betterpvp.progression.booster.item.ProfessionExpBoosterOneHour;

/**
 * Profession experience boosters.
 */
public final class BoostersFeature extends BaseFeature {

    @Inject
    BoostersFeature(BoosterListener boosterListener, BoosterCommand boosterCommand,
                    ProfessionExpBooster professionExpBooster,
                    ProfessionExpBoosterOneHour professionExpBoosterOneHour) {
        listen(boosterListener);
        command(boosterCommand);
        provide().items(professionExpBooster, professionExpBoosterOneHour);
    }

}
