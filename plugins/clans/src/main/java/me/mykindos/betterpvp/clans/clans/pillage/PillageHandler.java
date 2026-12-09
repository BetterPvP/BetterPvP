package me.mykindos.betterpvp.clans.clans.pillage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageTrackedEvent;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Singleton
public class PillageHandler {

    @Getter
    private final List<Pillage> activePillages = new ArrayList<>();

    private final Clans clans;



    @Inject
    PillageHandler(Clans clans) {
        this.clans = clans;
    }

    public List<Pillage> getPillagesOn(IClan clan) {
        return activePillages.stream().filter(pillage -> pillage.getPillaged().equals(clan)).toList();
    }

    public List<Pillage> getPillagesBy(IClan clan) {
        return activePillages.stream().filter(pillage -> pillage.getPillager().equals(clan)).toList();
    }

    public boolean isPillaging(IClan pillager, IClan pillaged) {
        return getPillage(pillager, pillaged).isPresent();
    }

    public Optional<Pillage> getPillage(IClan pillager, IClan pillaged) {
        return activePillages.stream().filter(pillage -> pillage.getPillager().equals(pillager)
                && pillage.getPillaged().equals(pillaged)).findFirst();
    }

    public boolean isBeingPillaged(IClan clan) {
        return activePillages.stream().anyMatch(pillage -> pillage.getPillaged().equals(clan));
    }

    /**
     * Tracks a pillage, unless one between the same clans is tracked already. This is the one place a pillage becomes
     * tracked here, so {@link PillageTrackedEvent} fires once per server whichever path got here first.
     */
    public boolean startPillage(Pillage pillage) {
        if (isPillaging(pillage.getPillager(), pillage.getPillaged())) {
            return false;
        }
        activePillages.add(pillage);
        UtilServer.callEvent(new PillageTrackedEvent(pillage));
        return true;
    }

    /**
     * Tracks a pillage another server started, or that was running before this server started. Only what
     * {@link PillageTrackedEvent} runs happens here, never the start's spoils.
     */
    public void adopt(Pillage pillage) {
        startPillage(pillage);
    }

    public void endPillage(Pillage pillage) {
        activePillages.remove(pillage);
        UtilMessage.broadcast("core.prefix.clans", Translations.component("clans.pillage.broadcast-ended",
                Component.text(pillage.getPillaged().getName(), NamedTextColor.YELLOW)).color(NamedTextColor.GRAY));
    }
}
