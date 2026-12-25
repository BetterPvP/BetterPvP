package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.views;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlerCardMenuTest {

    private static final SiteKey SITE = Camps.keyFor(42L);
    private static final int IDENTITY = 12;
    private static final int KIND = 14;

    private final Player player = mock(Player.class);
    private final Windowed previous = mock(Windowed.class);
    private final List<Object> backsTo = new ArrayList<>();
    private MockedConstruction<BackButton> backButtons;

    @BeforeAll
    static void menus() {
        MenuProbe.load();
    }

    @BeforeEach
    void setUp() {
        backButtons = mockConstruction(BackButton.class,
                (button, context) -> backsTo.addAll(context.arguments()));
    }

    @AfterEach
    void tearDown() {
        backButtons.close();
    }

    private static Settler settler(SettlerKind kind) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName("Tamsin Reed");
        settler.setRarity(SettlerRarity.RARE);
        settler.setKind(kind);
        return settler;
    }

    @Test
    void ac1_theCardShowsNameRarityAndHistory() {
        final Settler settler = settler(SettlerKind.RESIDENT);
        settler.setHistory("clans.settler.history.dungeon");
        settler.setHistoryArgs(List.of("the Sunken Keep"));

        final ItemView identity = view(new SettlerCardMenu(settler, previous), IDENTITY).orElseThrow();

        assertEquals("Tamsin Reed", text(identity.getDisplayName()));
        assertEquals(SettlerRarity.RARE.getColor(), identity.getDisplayName().color());
        assertEquals(text(SettlerTags.rarity(SettlerRarity.RARE)), text(identity.getLore().get(0)));
        assertTrue(mentions(identity.getLore().get(1), "clans.settler.history.dungeon"));
        assertTrue(text(identity.getLore().get(1)).contains("the Sunken Keep"));

        settler.setHistory(null);
        assertEquals(1, view(new SettlerCardMenu(settler, previous), IDENTITY).orElseThrow().getLore().size(),
                "no history, no history line");
    }

    @Test
    void ac1_theCardShowsWhetherItIsAWorkerOrAResident() {
        final ItemView worker = view(new SettlerCardMenu(settler(SettlerKind.WORKER), previous), KIND).orElseThrow();
        assertTrue(mentions(worker.getDisplayName(), "core.settler.kind.worker"));
        assertTrue(loreMentions(worker, "clans.settler.card.builds"));

        final ItemView resident = view(new SettlerCardMenu(settler(SettlerKind.RESIDENT), previous), KIND).orElseThrow();
        assertTrue(mentions(resident.getDisplayName(), "core.settler.kind.resident"));
        assertTrue(loreMentions(resident, "clans.settler.card.wanders"));
    }

    @Test
    void ac2_nothingOnTheCardCanBeClickedButBack() {
        final Settler busy = settler(SettlerKind.WORKER);
        busy.setAssignment(UUID.randomUUID().toString());

        final SettlerCardMenu card = new SettlerCardMenu(busy, previous);

        assertTrue(views(card).stream().allMatch(item -> item.getClickActions().isEmpty()));
        assertEquals(List.of(previous), backsTo);
    }

    @Test
    void aSettlerWhoIsGoneHasNoCard() {
        final SettlerService service = mock(SettlerService.class);
        when(service.roster(SITE)).thenReturn(Optional.of(new Roster()));

        MenuProbe.build(SettlerCards.class, service).open(player, SITE, UUID.randomUUID());

        verify(player, never()).openInventory(any(Inventory.class));
    }

    @Test
    void actionsAreAllowedOnlyWhereTheSiteIsLoaded() {
        final SettlerService service = mock(SettlerService.class);
        when(service.site(SITE)).thenReturn(Optional.empty());

        assertFalse(MenuProbe.build(SettlerCards.class, service).allows(player, SITE, SettlerAction.HIRE));
    }
}
