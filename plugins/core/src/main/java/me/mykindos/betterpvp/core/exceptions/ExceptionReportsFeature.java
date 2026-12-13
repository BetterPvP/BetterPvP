package me.mykindos.betterpvp.core.exceptions;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Reporting server errors to Discord.
 */
public final class ExceptionReportsFeature extends BaseFeature {

    @Inject
    ExceptionReportsFeature(ExceptionListener exceptionListener) {
        listen(exceptionListener);
    }
}
