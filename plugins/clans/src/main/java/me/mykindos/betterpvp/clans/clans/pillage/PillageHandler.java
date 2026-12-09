package me.mykindos.betterpvp.clans.clans.pillage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageAdoptEvent;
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

    /** Tracks a pillage, unless one between the same clans is tracked already. */
    public boolean startPillage(Pillage pillage) {
        if (isPillaging(pillage.getPillager(), pillage.getPillaged())) {
            return false;
        }
        activePillages.add(pillage);
        return true;
    }

    /**
     * Tracks a pillage another server started, or that was running before this server started, and shows its bars to
     * the two clans' members here. Only what {@link PillageAdoptEvent} runs happens again, never the start's spoils.
     */
    public void adopt(Pillage pillage) {
        if (startPillage(pillage)) {
            pillage.getSiegedBar().addViewer(pillage.getPillaged().asAudience());
            pillage.getSiegingBar().addViewer(pillage.getPillager().asAudience());
            UtilServer.callEvent(new PillageAdoptEvent(pillage));
        }
    }

    public void endPillage(Pillage pillage) {
        activePillages.remove(pillage);
        UtilMessage.broadcast("core.prefix.clans", Translations.component("clans.pillage.broadcast-ended",
                Component.text(pillage.getPillaged().getName(), NamedTextColor.YELLOW)).color(NamedTextColor.GRAY));
    }
}
