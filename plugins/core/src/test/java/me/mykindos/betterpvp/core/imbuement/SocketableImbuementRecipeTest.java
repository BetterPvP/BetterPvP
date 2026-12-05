package me.mykindos.betterpvp.core.imbuement;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.resolver.ExactResultParameter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Socketing a rune into an item on the imbuement pedestal")
class SocketableImbuementRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final Socketable rune = mock(Socketable.class);
    private final Socketable otherRune = mock(Socketable.class);
    private final SocketableItem runeItem = mock(SocketableItem.class);
    private final BaseItem sword = mock(BaseItem.class);
    private final SocketableImbuementRecipe recipe;

    SocketableImbuementRecipeTest() {
        when(runeItem.getSocketable()).thenReturn(rune);
        when(rune.canApply(any())).thenReturn(true);
        when(sword.getComponent(SocketableContainerComponent.class))
                .thenReturn(Optional.of(new SocketableContainerComponent(1, 1)));
        recipe = new SocketableImbuementRecipe(bench.factory(), sword, runeItem);
    }

    @Test
    @DisplayName("one rune and one item with a free socket match")
    void oneRuneAndOneFreeItemMatch() {
        assertTrue(recipe.matches(slots(runeStack(1), swordStack(1, new SocketableContainerComponent(2, 2)))));
    }

    @Test
    @DisplayName("a full item, a rune it already holds, or a rune it can't take doesn't match")
    void aFullOrIncompatibleItemDoesntMatch() {
        assertFalse(recipe.matches(slots(runeStack(1),
                swordStack(1, new SocketableContainerComponent(1, 1, List.of(otherRune))))));
        assertFalse(recipe.matches(slots(runeStack(1),
                swordStack(1, new SocketableContainerComponent(3, 3, List.of(rune))))));
        assertFalse(recipe.matches(slots(runeStack(1),
                swordStack(1, new SocketableContainerComponent(1, 1, List.of(), List.of(new NamespacedKey("core", "gone")))))));

        final ItemStack refused = swordStack(1, new SocketableContainerComponent(2, 2));
        when(rune.canApply(bench.instance(refused))).thenReturn(false);
        assertFalse(recipe.matches(slots(runeStack(1), refused)));
    }

    @Test
    @DisplayName("a socketable that allows duplicates matches an item that already holds it, while it has room")
    void duplicatesMatchWhileThereIsRoom() {
        when(rune.allowsDuplicates()).thenReturn(true);

        assertTrue(recipe.matches(slots(runeStack(1),
                swordStack(1, new SocketableContainerComponent(4, 4, List.of(rune, rune, rune))))));
        assertFalse(recipe.matches(slots(runeStack(1),
                swordStack(1, new SocketableContainerComponent(4, 4, List.of(rune, rune, rune, rune))))));
    }

    @Test
    @DisplayName("a socketable that refuses what the item already holds doesn't match, and gives its own reason")
    void aRefusingSocketableDoesntMatch() {
        final Component reason = Component.text("conflict");
        when(rune.allowsDuplicates()).thenReturn(true);
        when(rune.getSocketRefusal(any(), eq(List.of(otherRune)))).thenReturn(reason);
        final ItemStack holdsOther = swordStack(1, new SocketableContainerComponent(2, 4, List.of(otherRune)));

        assertFalse(recipe.matches(slots(runeStack(1), holdsOther)));
        assertSame(reason, SocketableImbuementRecipe.refusal(rune, bench.instance(holdsOther)));
        assertSame(reason, SocketableImbuementRecipe.refusal(List.of(bench.instance(holdsOther),
                bench.instance(runeStack(1)))));

        // Without that socketable already there, it goes in
        assertTrue(recipe.matches(slots(runeStack(1), swordStack(1, new SocketableContainerComponent(2, 4)))));
    }

    @Test
    @DisplayName("the reason a pair doesn't socket names a wrong item, a full item or a duplicate, and a valid pair has none")
    void refusalsExplainWhy() {
        when(rune.getDisplayName()).thenReturn(Component.text("Rune"));
        when(rune.getSocketedName()).thenReturn(Component.text("Rune"));

        assertNull(SocketableImbuementRecipe.refusal(rune,
                bench.instance(swordStack(1, new SocketableContainerComponent(2, 2)))));
        assertKey("core.block.imbuement.socket.no_free_socket", SocketableImbuementRecipe.refusal(rune,
                bench.instance(swordStack(1, new SocketableContainerComponent(1, 1, List.of(otherRune))))));
        assertKey("core.block.imbuement.socket.duplicate", SocketableImbuementRecipe.refusal(rune,
                bench.instance(swordStack(1, new SocketableContainerComponent(2, 2, List.of(rune))))));

        final ItemStack refused = swordStack(1, new SocketableContainerComponent(2, 2));
        when(rune.canApply(bench.instance(refused))).thenReturn(false);
        assertKey("core.block.imbuement.socket.wrong_item", SocketableImbuementRecipe.refusal(rune,
                bench.instance(refused)));
    }

    @Test
    @DisplayName("pedestal contents other than one socketable and one socketed item give no reason")
    void otherPedestalContentsGiveNoReason() {
        final ItemInstance full = bench.instance(swordStack(1,
                new SocketableContainerComponent(1, 1, List.of(otherRune))));
        final ItemInstance runeInstance = bench.instance(runeStack(1));

        assertNull(SocketableImbuementRecipe.refusal(List.of(full)));
        assertNull(SocketableImbuementRecipe.refusal(List.of(runeInstance, runeInstance)));
        assertNull(SocketableImbuementRecipe.refusal(List.of(full, full)));
        assertNull(SocketableImbuementRecipe.refusal(List.of(runeInstance, full, full)));
        assertKey("core.block.imbuement.socket.no_free_socket",
                SocketableImbuementRecipe.refusal(List.of(full, runeInstance)));
    }

    @Test
    @DisplayName("socketing a duplicate adds another copy")
    void socketingADuplicateAddsACopy() {
        when(rune.allowsDuplicates()).thenReturn(true);
        final ItemInstance target = bench.instance(swordStack(1,
                new SocketableContainerComponent(4, 4, List.of(rune, otherRune, rune))));
        final SocketableContainerComponent[] applied = new SocketableContainerComponent[1];
        when(target.withComponent(any())).thenAnswer(invocation -> {
            applied[0] = invocation.getArgument(0);
            return target;
        });

        recipe.applyRuneToItems(List.of(bench.instance(runeStack(1)), target));

        assertEquals(List.of(rune, otherRune, rune, rune), applied[0].getSocketables());
        assertEquals(3, applied[0].count(rune));
    }

    @Test
    @DisplayName("stacked runes, two items, a missing part or a third item don't match")
    void wrongCountsDontMatch() {
        final SocketableContainerComponent free = new SocketableContainerComponent(2, 2);
        assertFalse(recipe.matches(slots(runeStack(2), swordStack(1, free))));
        assertFalse(recipe.matches(slots(runeStack(1), swordStack(2, free))));
        assertFalse(recipe.matches(slots(runeStack(1), runeStack(1))));
        assertFalse(recipe.matches(slots(swordStack(1, free), swordStack(1, free))));
        assertFalse(recipe.matches(slots(runeStack(1))));
        assertFalse(recipe.matches(slots(runeStack(1), swordStack(1, free), swordStack(1, free))));
    }

    @Test
    @DisplayName("applying the rune adds it to the item's sockets and keeps the unknown runes")
    void applyingAddsTheRune() {
        final NamespacedKey unknown = new NamespacedKey("core", "gone");
        final ItemStack swordStack = swordStack(1, new SocketableContainerComponent(3, 4, List.of(otherRune),
                List.of(unknown)));
        final ItemInstance target = bench.instance(swordStack);
        final ItemInstance socketed = mock(ItemInstance.class);
        final SocketableContainerComponent[] applied = new SocketableContainerComponent[1];
        when(target.withComponent(any())).thenAnswer(invocation -> {
            applied[0] = invocation.getArgument(0);
            return socketed;
        });

        final ItemInstance result = recipe.applyRuneToItems(List.of(bench.instance(runeStack(1)), target));

        assertSame(socketed, result);
        assertEquals(List.of(otherRune, rune), applied[0].getSocketables());
        assertEquals(3, applied[0].getSockets());
        assertEquals(4, applied[0].getMaxSockets());
        assertEquals(List.of(unknown), applied[0].getUnknownRunes());
    }

    @Test
    @DisplayName("applying to items that aren't a valid pair fails")
    void applyingToAnInvalidPairFails() {
        assertThrows(IllegalArgumentException.class,
                () -> recipe.applyRuneToItems(List.of(bench.instance(runeStack(1)))));
    }

    @Test
    @DisplayName("a base item without sockets, or one the rune can't go on, can't have a recipe")
    void aRecipeNeedsACompatibleSocketedItem() {
        final BaseItem plain = mock(BaseItem.class);
        when(plain.getComponent(SocketableContainerComponent.class)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> new SocketableImbuementRecipe(bench.factory(), plain, runeItem));

        when(rune.canApply(sword)).thenReturn(false);
        assertThrows(IllegalArgumentException.class,
                () -> new SocketableImbuementRecipe(bench.factory(), sword, runeItem));
    }

    @Test
    @DisplayName("a pair the socketable refuses still previews, is found by its result, and is hidden until it's accepted")
    void aRefusedPairPreviewsButIsHidden() {
        final ItemInstance preview = mock(ItemInstance.class);
        final SocketableContainerComponent[] applied = {new SocketableContainerComponent(1, 1)};
        when(bench.factory().createPreview(sword)).thenReturn(preview);
        when(preview.getComponent(SocketableContainerComponent.class))
                .thenAnswer(invocation -> Optional.of(applied[0]));
        when(preview.withComponent(any())).thenAnswer(invocation -> {
            applied[0] = invocation.getArgument(0);
            return preview;
        });
        final Component[] refusal = {Component.text("changes none of its skills")};
        when(rune.getSocketRefusal(eq(sword), eq(List.of()))).thenAnswer(invocation -> refusal[0]);

        assertSame(preview, recipe.previewResult().getPrimaryResult());
        assertEquals(List.of(rune), applied[0].getSocketables());
        assertTrue(new ExactResultParameter(sword).test(recipe));
        assertFalse(recipe.isListed());

        // Skills loading or augments reloading can lift the refusal without registering the recipe again
        refusal[0] = null;
        assertTrue(recipe.isListed());

        when(rune.getStandaloneRefusal()).thenReturn(Component.text("not in the game yet"));
        assertFalse(recipe.isListed());
    }

    @Test
    @DisplayName("its ingredients are one rune and one item")
    void itsIngredientsAreOneRuneAndOneItem() {
        assertSame(runeItem, recipe.getIngredients().get(0).getBaseItem());
        assertSame(sword, recipe.getIngredients().get(1).getBaseItem());
        assertEquals(1, recipe.getIngredients().get(0).getAmount());
    }

    private static void assertKey(String key, Component component) {
        assertEquals(key, assertInstanceOf(TranslatableComponent.class, component).key());
    }

    private ItemStack runeStack(int amount) {
        return bench.stack(runeItem, amount);
    }

    private ItemStack swordStack(int amount, SocketableContainerComponent container) {
        final ItemStack stack = bench.stack(sword, amount);
        when(bench.instance(stack).getComponent(SocketableContainerComponent.class)).thenReturn(Optional.of(container));
        return stack;
    }
}
