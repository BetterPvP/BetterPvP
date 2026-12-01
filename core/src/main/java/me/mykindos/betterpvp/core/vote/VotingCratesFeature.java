package me.mykindos.betterpvp.core.vote;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

/**
 * The voting crate item, which opens the voting crate menu when used.
 */
public final class VotingCratesFeature implements Feature {

    private final VotingCrateItem crate;

    @Inject
    VotingCratesFeature(VotingCrateItem crate) {
        this.crate = crate;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(crate).build();
    }
}
