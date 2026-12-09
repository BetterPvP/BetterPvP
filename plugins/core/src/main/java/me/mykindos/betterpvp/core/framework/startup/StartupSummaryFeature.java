package me.mykindos.betterpvp.core.framework.startup;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/** Logs what each BetterPvP plugin registered once the server has started. See {@link StartupSummary}. */
public final class StartupSummaryFeature extends BaseFeature {

    @Inject
    StartupSummaryFeature(StartupSummary summary) {
        listen(summary);
    }
}
