package me.mykindos.betterpvp.core.vote;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The voting crate item, which opens the voting crate menu when used.
 */
public final class VotingCratesFeature extends BaseFeature {

    @Inject
    VotingCratesFeature(VotingCrateItem crate) {
        provide().items(crate);
    }
}
