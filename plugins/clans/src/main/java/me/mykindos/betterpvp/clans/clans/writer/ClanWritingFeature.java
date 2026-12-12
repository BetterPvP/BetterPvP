package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Keeps this server's clans in step with the clans and ledger services: it follows clan changes and balances from the
 * moment the plugin enables, and every few seconds the change feed looks for changes it missed.
 */
public final class ClanWritingFeature extends BaseFeature {

    private final ClanWriter writer;
    private final ClanBank bank;

    @Inject
    ClanWritingFeature(ClanChangeWatch changeWatch, ClanWriter writer, ClanBank bank) {
        tick(changeWatch);
        this.writer = writer;
        this.bank = bank;
    }

    /** Before the clans load, so their changes and balances are followed from the first moment. */
    @Override
    public void enable() {
        writer.start();
        bank.start();
    }

    @Override
    public void disable() {
        writer.stop();
    }

}
