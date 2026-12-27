package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Messages carry a blue prefix and fall back to gray, translation keys are sent as translations and anything else as
 * MiniMessage text, and broadcasts reach every player.
 */
class UtilMessageTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeAll
    static void registerBundle() {
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(UtilMessageTest.class.getClassLoader(), "translations.core");
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aPrefixedMessageIsBlueThenGray() {
        UtilMessage.message(player, Component.text("Clans"), "<alt>Alice</alt> joined");

        final Component sent = player.nextComponentMessage();
        assertEquals("Clans> Alice joined", plain(sent));
        assertEquals(NamedTextColor.BLUE, sent.color());
        final Component body = sent.children().getLast();
        assertEquals(NamedTextColor.GRAY, body.color());
        assertEquals(NamedTextColor.GREEN, body.children().getFirst().color());
    }

    @Test
    void aKnownKeyIsSentAsATranslationAndAnythingElseAsText() {
        UtilMessage.message(player, Component.text("Copy"), "core.util.copy_command.hover");
        UtilMessage.message(player, Component.text("Copy"), "not.a.key");

        final Component translated = player.nextComponentMessage().children().getLast();
        assertEquals("core.util.copy_command.hover", assertInstanceOf(TranslatableComponent.class, translated).key());
        assertEquals("Copy> not.a.key", plain(player.nextComponentMessage()));
    }

    @Test
    void keysAreTranslatedForThePrefixAndTheMessage() {
        UtilMessage.message(player, "core.util.copy_command.hover", "core.util.table_of_contents.hover",
                Component.text(4));

        final Component sent = player.nextComponentMessage();
        assertEquals("core.util.copy_command.hover", ((TranslatableComponent) sent).key());
        final TranslatableComponent body = (TranslatableComponent) sent.children().getLast();
        assertEquals("core.util.table_of_contents.hover", body.key());
        assertEquals("4", plain(body.arguments().getFirst().asComponent()));
    }

    @Test
    void plainValuesFillThePlaceholdersOfAKey() {
        UtilMessage.message(player, "core.prefix.command", "core.command.iteminfo.data_entry", "Level", 30);

        final Component sent = player.nextComponentMessage().children().getLast();
        assertEquals("Level: 30", plain(Translations.render(sent, Locale.ENGLISH)));
    }

    @Test
    void aFormattedMessageFillsItsArguments() {
        UtilMessage.message(player, "shop.prefix", "Paid %s coins", 30);
        UtilMessage.simpleMessage(player, "Shop", "Got %d items", 2);
        UtilMessage.simpleMessage(player, "<red>%d left", 3);

        final Component paid = player.nextComponentMessage();
        assertEquals("shop.prefix", key(paid));
        assertEquals("Paid 30 coins", key(paid.children().getLast()));
        assertEquals("Shop> Got 2 items", plain(player.nextComponentMessage()));
        final Component left = player.nextComponentMessage();
        assertEquals("3 left", plain(left));
        assertEquals(NamedTextColor.RED, left.compact().color());
    }

    @Test
    void aMessageWithASoundPlaysAPling() {
        UtilMessage.message(player, "Clans", "Ding", true);
        UtilMessage.message(player, "Clans", "Quiet", false);

        assertEquals(1, player.getHeardSounds().size(), "only the message asking for a sound plays one");
        assertEquals("Ding", key(player.nextComponentMessage().children().getLast()));
        assertEquals("Quiet", key(player.nextComponentMessage().children().getLast()));
    }

    @Test
    void unformattedMessagesAreSentAsTheyAre() {
        UtilMessage.message(player, "<red>raw</red>");
        final Component exact = Component.text("exact", NamedTextColor.GOLD);
        UtilMessage.message(player, exact);
        UtilMessage.message(player, "core.util.copy_command.hover", new Component[0]);

        assertEquals("<red>raw</red>", plain(player.nextComponentMessage()));
        assertEquals(exact, player.nextComponentMessage());
        assertEquals(NamedTextColor.GRAY, player.nextComponentMessage().color());
    }

    @Test
    void plainAndSpacedMessagesHaveNoPrefix() {
        UtilMessage.plain(player, Component.text("feedback"));
        UtilMessage.spaced(player, Component.text("one"), Component.text("two"));

        final Component feedback = player.nextComponentMessage();
        assertEquals("feedback", plain(feedback));
        assertEquals(NamedTextColor.GRAY, feedback.color());
        assertEquals(Component.empty(), player.nextComponentMessage());
        assertEquals("one", plain(player.nextComponentMessage()));
        assertEquals("two", plain(player.nextComponentMessage()));
        assertEquals(Component.empty(), player.nextComponentMessage());
    }

    @Test
    void aCommandHintEndsWithTheRankItNeeds() {
        UtilMessage.message(player, "/ban", "Bans a player", Rank.HELPER);

        assertEquals("/ban Bans a player " + plain(Rank.HELPER.getTag(Rank.ShowTag.LONG, false)),
                plain(player.nextComponentMessage()));
    }

    @Test
    void aHoverMessageShowsItsHoverOnThePrefix() {
        UtilMessage.simpleMessage(player, "Info", "<green>hover me", Component.text("details"));

        final Component sent = player.nextComponentMessage();
        assertEquals("Info> hover me", plain(sent));
        assertEquals(HoverEvent.showText(Component.text("details")), sent.hoverEvent());
    }

    @Test
    void simpleMessagesTakeTheirPrefixAsText() {
        UtilMessage.simpleMessage(player, "Game", Component.text("starting"));
        UtilMessage.simpleMessage(player, "Game", "<yellow>soon");
        UtilMessage.simpleMessage(player, "§cno legacy colours");

        assertEquals("Game> starting", plain(player.nextComponentMessage()));
        assertEquals("Game> soon", plain(player.nextComponentMessage()));
        assertEquals("no legacy colours", plain(player.nextComponentMessage()));
    }

    @Test
    void miniMessageTextLosesItalicsAndKnowsTheHouseTags() {
        final Component text = UtilMessage.getMiniMessage("<val>%d</val> hits", 3);

        assertEquals("3 hits", plain(text));
        assertEquals(TextDecoration.State.FALSE, text.decoration(TextDecoration.ITALIC));
        assertEquals(NamedTextColor.GREEN, text.children().getFirst().color());
        assertEquals(UtilMessage.deserialize("<orange>x"), UtilMessage.deserialize("<orange>%s", "x"));
        assertEquals(TextDecoration.State.FALSE, UtilMessage.getMiniMessage("plain").decoration(TextDecoration.ITALIC));
    }

    @Test
    void aCopyLinkCopiesItsTextWhenClicked() {
        final Component link = UtilMessage.copyCommand("/clan join", "join");

        assertEquals("/clan join", plain(link));
        assertEquals(ClickEvent.copyToClipboard("join"), link.clickEvent());
        assertEquals(ClickEvent.copyToClipboard("/c"), UtilMessage.copyCommand("/c").clickEvent());
    }

    @Test
    void aContentsEntryTurnsToItsPage() {
        final Component entry = UtilMessage.tableOfContentsEntry("Clans", 3);

        assertEquals("Clans: 3", plain(entry));
        assertEquals(ClickEvent.changePage(3), entry.children().getFirst().clickEvent());
    }

    @Test
    void noPrefixIsNothing() {
        assertEquals(Component.empty(), UtilMessage.getPrefix((Component) null));
        assertEquals("Tag> ", plain(UtilMessage.getPrefix("Tag")));
    }

    @Test
    void broadcastsReachEveryPlayer() {
        final PlayerMock other = server.addPlayer();

        UtilMessage.broadcast("<gold>Server restarting");
        UtilMessage.broadcast(Component.text("raw"));
        UtilMessage.broadcast(Component.text("Event"), Component.text("started"));
        UtilMessage.broadcast("core.util.copy_command.hover", Component.text("keyed prefix"));
        UtilMessage.broadcast("core.util.copy_command.hover", "core.util.copy_command.hover");
        UtilMessage.broadcast("", "core.util.table_of_contents.hover", Component.text(2));

        assertHeardEveryBroadcast(player);
        assertHeardEveryBroadcast(other);
    }

    @Test
    void aLocalisedBroadcastIsBuiltForEachPlayersLocale() {
        final PlayerMock other = server.addPlayer();
        other.setLocale(Locale.GERMANY);

        UtilMessage.broadcastLocalized(locale -> Component.text(locale.getLanguage()));

        assertEquals("en", plain(player.nextComponentMessage()));
        assertEquals("de", plain(other.nextComponentMessage()));
    }

    private static void assertHeardEveryBroadcast(PlayerMock target) {
        assertEquals("Server restarting", plain(target.nextComponentMessage()));
        assertEquals("raw", plain(target.nextComponentMessage()));
        assertEquals("Event> started", plain(target.nextComponentMessage()));
        final Component keyed = target.nextComponentMessage();
        assertEquals("core.util.copy_command.hover", key(keyed));
        assertEquals("keyed prefix", plain(keyed.children().getLast()));
        assertEquals("core.util.copy_command.hover", ((TranslatableComponent) target.nextComponentMessage()).key());
        assertEquals("core.util.table_of_contents.hover",
                ((TranslatableComponent) target.nextComponentMessage().children().getLast()).key());
        assertNull(target.nextComponentMessage());
    }

    private static String key(Component component) {
        return assertInstanceOf(TranslatableComponent.class, component).key();
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
