package me.mykindos.betterpvp.core.item.component.impl.socketables;

import me.mykindos.betterpvp.core.item.FakeItemData;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.serialization.RuneContainerSerializer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runes and augments in the same sockets: duplicates where the socketable allows them, the socket lore, and saving.
 */
@DisplayName("Sockets shared by runes and augments")
class SharedSocketsTest {

    private static final TextColor EPIC = NamedTextColor.DARK_PURPLE;

    private final Socketable rune = socketable("core", "test_rune", false, NamedTextColor.GREEN);
    private final Socketable augment = socketable("champions", "swiftness_4", true, EPIC);
    private final Socketable otherAugment = socketable("champions", "axe_mastery_2", true, EPIC);

    @Test
    @DisplayName("only socketables that allow duplicates do so, and runes stay unique by default")
    void duplicatesAreOptIn() {
        // Socketables in this package are listed by SocketablesModuleTest, so the fixtures here are mocks
        final Socketable plain = mock(Socketable.class, CALLS_REAL_METHODS);
        when(plain.getName()).thenReturn("plain");

        assertFalse(plain.allowsDuplicates());
        assertEquals(NamedTextColor.GREEN, plain.getSocketColor());
        assertEquals(plain.getDisplayName(), plain.getSocketedName());
        assertTrue(augment.allowsDuplicates());
    }

    @Test
    @DisplayName("four sockets hold four identical augments, or any mix, and survive a save and load")
    void fourSocketsSurviveSaveAndLoad() {
        final SocketableRegistry registry = new SocketableRegistry(Set.of(rune, augment, otherAugment), Set.of());
        final RuneContainerSerializer serializer = new RuneContainerSerializer(registry);

        for (List<Socketable> held : List.of(
                List.of(augment, augment, augment, augment),
                List.of(rune, augment, augment, otherAugment),
                List.of(augment, rune, otherAugment, augment))) {
            final PersistentDataContainer saved = new FakeItemData().container();
            serializer.serialize(new SocketableContainerComponent(4, 4, held), saved);

            final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);

            assertEquals(held, loaded.getSocketables());
            assertEquals(4, loaded.getSockets());
            assertFalse(loaded.hasAvailableSockets());
            assertTrue(loaded.getUnknownRunes().isEmpty());
        }
    }

    @Test
    @DisplayName("a rune is still found, and counted once, among augments")
    void runesAreFoundAmongAugments() {
        final SocketableContainerComponent container = new SocketableContainerComponent(4, 4,
                List.of(augment, rune, augment, otherAugment));

        assertTrue(container.hasRune(rune));
        assertEquals(1, container.count(rune));
        assertEquals(2, container.count(augment));
        assertEquals(1, container.count(otherAugment));
    }

    @Test
    @DisplayName("repeated augments share one counted line in their rarity colour, and free sockets say Empty Socket")
    void loreGroupsRepeatsAndShowsEmptySockets() {
        final SocketableContainerComponent container = new SocketableContainerComponent(4, 4,
                List.of(augment, rune, augment));

        final List<Component> lines = container.getLines(mock(ItemInstance.class));

        // augment ×2, its description, gap, rune, its description, gap, one empty socket
        assertEquals(7, lines.size());
        final Component augmentLine = lines.get(0);
        assertEquals("[✔] swiftness_4 ×2", plain(augmentLine));
        assertEquals(EPIC, socketedName(augmentLine).color());
        assertEquals("[✔] test_rune", plain(lines.get(3)));
        assertEquals(NamedTextColor.GREEN, socketedName(lines.get(3)).color());
        assertEquals(Component.empty(), lines.get(2));
        assertEquals(Component.empty(), lines.get(5));

        final TranslatableComponent empty = (TranslatableComponent) lines.get(6).children().getLast();
        assertEquals("core.socketable.empty-socket", empty.key());
    }

    @Test
    @DisplayName("a full container ends without a trailing gap")
    void fullContainerHasNoTrailingGap() {
        final SocketableContainerComponent container = new SocketableContainerComponent(4, 4,
                List.of(augment, augment, augment, augment));

        final List<Component> lines = container.getLines(mock(ItemInstance.class));

        assertEquals(2, lines.size());
        assertEquals("[✔] swiftness_4 ×4", plain(lines.getFirst()));
    }

    private static Component socketedName(Component line) {
        return line.children().get(3);
    }

    private static String plain(Component component) {
        final StringBuilder builder = new StringBuilder();
        if (component instanceof TextComponent text) {
            builder.append(text.content());
        }
        for (Component child : component.children()) {
            builder.append(plain(child));
        }
        return builder.toString();
    }

    private static Socketable socketable(String namespace, String id, boolean duplicates, TextColor color) {
        final Socketable socketable = mock(Socketable.class);
        when(socketable.getKey()).thenReturn(new NamespacedKey(namespace, id));
        when(socketable.getName()).thenReturn(id);
        when(socketable.getSocketedName()).thenReturn(Component.text(id));
        when(socketable.getDescriptionLines()).thenReturn(List.of(Component.text(id + " description")));
        // Socketables whose copies don't stack describe any number of copies as one
        when(socketable.getDescriptionLines(anyInt())).thenAnswer(invocation -> socketable.getDescriptionLines());
        when(socketable.allowsDuplicates()).thenReturn(duplicates);
        when(socketable.getSocketColor()).thenReturn(color);
        return socketable;
    }
}
