package me.mykindos.betterpvp.clans.world.ship.crew.menu;

import lombok.NonNull;
import me.mykindos.betterpvp.clans.world.ship.crew.menu.button.CrewMemberButton;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.window.Window;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.impl.HorizontalScrollGui;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The quartermaster's book: who is sailing with you.
 * <p>
 * Only the captain sees buttons that do anything — a member opening this is reading a roster, not editing one.
 */
public class CrewMenu extends AbstractGui implements Windowed {

    private final CrewService crewService;
    private final Crew crew;
    private final Player viewer;

    private final HorizontalScrollGui rosterBand = new HorizontalScrollGui(9, 1);

    public CrewMenu(@NotNull CrewService crewService, @NotNull Crew crew, @NotNull Player viewer) {
        super(9, 3);
        this.crewService = crewService;
        this.crew = crew;
        this.viewer = viewer;

        fill(0, 9, Menu.BACKGROUND_GUI_ITEM, true);
        fillRectangle(0, 1, rosterBand, true);
        fill(18, 27, Menu.BACKGROUND_GUI_ITEM, true);

        refresh();
    }

    /**
     * Rebuilds the roster from the crew as it stands. Offline players are skipped rather than shown greyed out: they
     * cannot be taken aboard, and a head that does nothing when clicked reads as a broken button.
     */
    public void refresh() {
        final List<Item> roster = new ArrayList<>();
        for (UUID member : crew.roster()) {
            final Player online = Bukkit.getPlayer(member);
            if (online != null) {
                roster.add(new CrewMemberButton(crewService, crew, online, this::refresh));
            }
        }
        rosterBand.setItems(roster);
    }

    private boolean isCaptain() {
        return crew.getCaptain().equals(viewer.getUniqueId());
    }

    @Override
    public Window show(@NonNull Player player) {
        return Windowed.super.show(player);
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component(isCaptain() ? "clans.crew.menu.title.captain" : "clans.crew.menu.title.member");
    }
}
