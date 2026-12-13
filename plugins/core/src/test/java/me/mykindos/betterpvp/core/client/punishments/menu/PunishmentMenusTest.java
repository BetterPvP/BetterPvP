package me.mykindos.betterpvp.core.client.punishments.menu;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.punishments.rules.Rule;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.punishments.types.RevokeType;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.menu.Windowed;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The staff punishment menus: the punish menu lists each category's rules and the target's latest punishments, a rule
 * asks for confirmation before it punishes, a punishment opens the revoke menu, and the rules menu lists every rule.
 */
class PunishmentMenusTest {

    /** The first slot a collection view lists its items in, inside its border. */
    private static final int FIRST_LISTED = 10;

    private final Map<String, Rule> rules = Map.of(
            "hacking", new Rule("Fly", List.of(), "hacking", List.of("No flying"), Material.FEATHER),
            "gameplay", new Rule("Trapping", List.of(), "gameplay", List.of("No trapping"), Material.COBWEB),
            "chat", new Rule("Spam", List.of(), "chat", List.of("No spam"), Material.BOOK),
            "other", new Rule("Advertising", List.of(), "other", List.of("No ads"), Material.OAK_SIGN));

    private ServerMock server;
    private PlayerMock staff;
    private Client staffClient;
    private Client target;
    private PunishmentHandler handler;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        staff = server.addPlayer("Staff");
        staffClient = client(staff.getUniqueId(), "Staff", Rank.ADMIN);
        target = client(UUID.randomUUID(), "Alex", Rank.PLAYER);
        handler = mock(PunishmentHandler.class);
        when(handler.getApplyPunishmentItemList(any(), anyString(), any(), any(), any())).thenAnswer(call -> {
            final Rule rule = rules.get(call.<String>getArgument(1));
            return List.<Item>of(new ApplyPunishmentItem(call.getArgument(0), rule, call.getArgument(2),
                    call.getArgument(3), handler, call.getArgument(4)));
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("The punish menu shows the four categories, the history button and the latest punishments")
    void punishMenuLayout() {
        final long now = System.currentTimeMillis();
        target.getPunishments().add(punishment(1, now - 10_000, now + 60_000));
        final Punishment expired = punishment(2, now - 120_000, now - 60_000);
        target.getPunishments().add(expired);

        final PunishmentMenu menu = new PunishmentMenu(staffClient, target, "flying", handler, null);
        menu.show(staff);

        final Inventory shown = MenuWindows.shown(staff);
        assertEquals(45, shown.getSize());
        assertEquals(Material.IRON_SWORD, shown.getItem(10).getType());
        assertEquals(Material.ANVIL, shown.getItem(12).getType());
        assertEquals(Material.WRITABLE_BOOK, shown.getItem(14).getType());
        assertEquals(Material.PAPER, shown.getItem(16).getType());
        assertEquals(Material.ENCHANTING_TABLE, shown.getItem(44).getType());
        // The active punishment comes first, then the expired one, each as its rule's item
        assertEquals(Material.BOOK, shown.getItem(28).getType());
        assertEquals(Material.BOOK, shown.getItem(29).getType());
        assertEquals("core.menu.punishment.title", key(menu.getTitle()));
    }

    @Test
    @DisplayName("Each category opens its rules, and confirming a rule punishes the target with the given reason")
    void categoryRuleConfirmPunishes() {
        assertCategoryOpens(12, Material.COBWEB);
        assertCategoryOpens(14, Material.BOOK);
        assertCategoryOpens(16, Material.OAK_SIGN);

        new PunishmentMenu(staffClient, target, "flying", handler, null).show(staff);
        MenuWindows.click(staff, 10, ClickType.LEFT);
        assertEquals(Material.FEATHER, MenuWindows.shown(staff).getItem(FIRST_LISTED).getType());

        MenuWindows.click(staff, FIRST_LISTED, ClickType.RIGHT);
        verify(handler, never()).punish(any(), any(), any(), any());
        MenuWindows.click(staff, FIRST_LISTED, ClickType.LEFT);
        MenuWindows.click(staff, 10, ClickType.LEFT);

        verify(handler).punish(staffClient, target, "flying", rules.get("hacking"));
    }

    @Test
    @DisplayName("Declining a rule's confirmation goes back to the menu it came from")
    void declineGoesBack() {
        final Windowed previous = mock(Windowed.class);
        final ApplyPunishmentItem item = new ApplyPunishmentItem(staffClient, rules.get("chat"), target, "spam",
                handler, previous);
        item.handleClick(ClickType.LEFT, staff, null);

        MenuWindows.click(staff, 16, ClickType.LEFT);

        verify(previous).show(staff);
        verify(handler, never()).punish(any(), any(), any(), any());
    }

    @Test
    @DisplayName("The history button lists the target's punishments, and an active one opens the revoke menu")
    void historyOpensRevoke() {
        final long now = System.currentTimeMillis();
        final Punishment active = punishment(1, now - 10_000, now + 60_000);
        target.getPunishments().add(active);
        new PunishmentMenu(staffClient, target, "appealed", handler, null).show(staff);

        MenuWindows.click(staff, 44, ClickType.LEFT);
        assertEquals(Material.BOOK, MenuWindows.shown(staff).getItem(FIRST_LISTED).getType());

        MenuWindows.click(staff, FIRST_LISTED, ClickType.LEFT);
        final Inventory revoke = MenuWindows.shown(staff);
        assertEquals(27, revoke.getSize());
        assertEquals(Material.HOPPER, revoke.getItem(10).getType());
        assertEquals(Material.BOOK, revoke.getItem(13).getType());
        assertEquals(Material.REDSTONE_BLOCK, revoke.getItem(16).getType());
    }

    @Test
    @DisplayName("Revoking as an appeal or as incorrect asks first, and declining reopens the revoke menu")
    void revokeMenuRevokes() {
        final long now = System.currentTimeMillis();
        final Punishment active = punishment(1, now - 10_000, now + 60_000);
        final PunishmentItem item = new PunishmentItem(active, handler, "appealed", null, "Staff", null);

        item.handleClick(ClickType.LEFT, staff, null);
        assertEquals("core.menu.revoke.title", key(new RevokeMenu(active, "x", item, handler, null).getTitle()));

        MenuWindows.click(staff, 10, ClickType.RIGHT);
        assertEquals(27, MenuWindows.shown(staff).getSize(), "a right click leaves the revoke menu open");
        MenuWindows.click(staff, 10, ClickType.LEFT);
        MenuWindows.click(staff, 10, ClickType.LEFT);
        verify(handler).revoke(active, staff.getUniqueId(), RevokeType.APPEAL, "appealed");

        item.handleClick(ClickType.LEFT, staff, null);
        MenuWindows.click(staff, 16, ClickType.LEFT);
        MenuWindows.click(staff, 16, ClickType.LEFT);
        assertEquals(27, MenuWindows.shown(staff).getSize(), "declining reopens the revoke menu");
        MenuWindows.click(staff, 16, ClickType.LEFT);
        MenuWindows.click(staff, 10, ClickType.LEFT);
        verify(handler).revoke(active, staff.getUniqueId(), RevokeType.INCORRECT, "appealed");

        item.handleClick(ClickType.LEFT, staff, null);
        MenuWindows.click(staff, 10, ClickType.LEFT);
        MenuWindows.click(staff, 16, ClickType.LEFT);
        verify(handler, never()).revoke(any(), any(), eq(RevokeType.APPEAL), eq("other"));
    }

    @Test
    @DisplayName("A revoked punishment, or one shown without a revoke reason, opens nothing")
    void revokedOpensNothing() {
        final long now = System.currentTimeMillis();
        final Punishment revoked = punishment(1, now - 10_000, now + 60_000);
        revoked.setRevoker(UUID.randomUUID());
        revoked.setRevokeType(RevokeType.APPEAL);
        revoked.setRevokeTime(now - 1_000);
        revoked.setRevokeReason("appealed");

        new PunishmentItem(revoked, handler, "again", null, "Staff", "Admin").handleClick(ClickType.LEFT, staff, null);
        new PunishmentItem(punishment(2, now, now + 60_000), handler, true, null, "Staff", null)
                .handleClick(ClickType.LEFT, staff, null);

        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(staff));
        assertNotNull(new PunishmentItem(revoked, handler, true, null, null, null).getItemProvider());
    }

    @Test
    @DisplayName("The rules menu opens each category's rules, which do nothing when clicked")
    void rulesMenu() {
        final RuleManager ruleManager = mock(RuleManager.class);
        when(ruleManager.getRuleItemList(anyString()))
                .thenAnswer(call -> List.<Item>of(new RuleItem(rules.get(call.<String>getArgument(0)))));
        final RuleMenu menu = new RuleMenu(ruleManager, null);
        assertEquals("core.menu.rules.title", key(menu.getTitle()));

        assertRulesOpen(menu, 10, Material.FEATHER);
        assertRulesOpen(menu, 12, Material.COBWEB);
        assertRulesOpen(menu, 14, Material.BOOK);
        assertRulesOpen(menu, 16, Material.OAK_SIGN);
    }

    private void assertCategoryOpens(int slot, Material rule) {
        new PunishmentMenu(staffClient, target, "flying", handler, null).show(staff);
        MenuWindows.click(staff, slot, ClickType.LEFT);
        assertEquals(rule, MenuWindows.shown(staff).getItem(FIRST_LISTED).getType());
    }

    private void assertRulesOpen(RuleMenu menu, int slot, Material rule) {
        menu.show(staff);
        assertEquals(27, MenuWindows.shown(staff).getSize());
        MenuWindows.click(staff, slot, ClickType.LEFT);
        MenuWindows.click(staff, FIRST_LISTED, ClickType.LEFT);
        assertEquals(rule, MenuWindows.shown(staff).getItem(FIRST_LISTED).getType(), "a rule stays put when clicked");
    }

    private Punishment punishment(long id, long applied, long expires) {
        return new Punishment(id, target.getId(), target.getUniqueId(), PunishmentTypes.MUTE, rules.get("chat"),
                applied, expires, "spam", staff.getUniqueId());
    }

    private static Client client(UUID uuid, String name, Rank rank) {
        final String id = uuid.toString();
        return new Client(name.hashCode(), new Gamer(name.hashCode(), id), id, name, rank);
    }

    private static String key(Component component) {
        return ((TranslatableComponent) component).key();
    }
}
