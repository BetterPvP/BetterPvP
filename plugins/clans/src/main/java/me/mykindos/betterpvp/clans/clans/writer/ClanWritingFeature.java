package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Keeps this server's clans in step with the clans service: it hears each clan and coin change from the moment the
 * plugin enables, and every few seconds the change feed looks for changes it missed.
 */
public final class ClanWritingFeature implements Feature {

    private final ClanChangeWatch changeWatch;
    private final ClanWriter writer;
    private final ClanBank bank;

    @Inject
    ClanWritingFeature(ClanChangeWatch changeWatch, ClanWriter writer, ClanBank bank) {
        this.changeWatch = changeWatch;
        this.writer = writer;
        this.bank = bank;
    }

    @Override
    public void enable() {
        writer.start();
        bank.start();
    }

    @Override
    public void disable() {
        writer.stop();
        bank.stop();
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(changeWatch);
    }

}
