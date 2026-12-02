package me.mykindos.betterpvp.core.access;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccessComponent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An item restricted for a scope is allowed only when every provider that gates that scope is satisfied. Items that
 * don't enforce the scope are always allowed.
 */
@DisplayName("Item access")
class ItemAccessServiceTest {

    private static final Key SWORD = Key.key("betterpvp", "ancient_sword");

    private final ItemAccessService service = new ItemAccessService();
    private final Player player = mock(Player.class);

    @Test
    @DisplayName("an item that doesn't enforce the scope is allowed, whatever the providers say")
    void notEnforced() {
        service.register(provider(requirement(Set.of(AccessScope.USE), false)));

        assertTrue(service.isAllowed(player, item(Set.of(AccessScope.WEAR)), SWORD, AccessScope.USE));
        assertTrue(service.isAllowed(player, mock(BaseItem.class), SWORD, AccessScope.USE));
        assertTrue(service.firstBlocker(player, item(Set.of()), SWORD, AccessScope.USE).isEmpty());
    }

    @Test
    @DisplayName("an enforced scope is blocked by an unsatisfied requirement that gates it")
    void blocked() {
        final AccessRequirement level = requirement(Set.of(AccessScope.USE, AccessScope.DAMAGE), false);
        service.register(provider(requirement(Set.of(AccessScope.USE), true)));
        service.register(provider(level));
        final BaseItem sword = item(Set.of(AccessScope.USE, AccessScope.CRAFT));

        assertFalse(service.isAllowed(player, sword, SWORD, AccessScope.USE));
        assertEquals(level, service.firstBlocker(player, sword, SWORD, AccessScope.USE).orElseThrow());
        assertTrue(service.isAllowed(player, sword, SWORD, AccessScope.CRAFT));
        assertTrue(service.firstBlocker(player, sword, SWORD, AccessScope.CRAFT).isEmpty());
    }

    @Test
    @DisplayName("providers with nothing to say, or only satisfied requirements, allow it")
    void allowed() {
        service.register((viewer, key) -> Optional.empty());
        service.register(provider(requirement(Set.of(AccessScope.USE), true)));

        assertTrue(service.isAllowed(player, item(Set.of(AccessScope.USE)), SWORD, AccessScope.USE));
    }

    @Test
    @DisplayName("an unregistered provider no longer counts, and every provider's requirement is listed for lore")
    void registry() {
        final AccessRequirement gate = requirement(Set.of(AccessScope.USE), false);
        final ItemAccessProvider provider = provider(gate);
        final AccessRequirement met = requirement(Set.of(AccessScope.WEAR), true);
        service.register(provider);
        service.register(provider(met));
        service.register((viewer, key) -> Optional.empty());

        assertEquals(List.of(gate, met), service.getRequirements(null, SWORD));

        service.unregister(provider);
        assertTrue(service.isAllowed(player, item(Set.of(AccessScope.USE)), SWORD, AccessScope.USE));
        assertEquals(List.of(met), service.getRequirements(player, SWORD));
    }

    private static BaseItem item(Set<AccessScope> enforced) {
        final RestrictedAccessComponent restricted = mock(RestrictedAccessComponent.class);
        when(restricted.getEnforcedScopes()).thenReturn(enforced);
        final BaseItem item = mock(BaseItem.class);
        when(item.getComponent(RestrictedAccessComponent.class)).thenReturn(Optional.of(restricted));
        return item;
    }

    private static ItemAccessProvider provider(AccessRequirement requirement) {
        return (viewer, key) -> key.equals(SWORD) ? Optional.of(requirement) : Optional.empty();
    }

    private static AccessRequirement requirement(Set<AccessScope> gated, boolean satisfied) {
        return new AccessRequirement(Key.key("betterpvp", "level"), Component.text("Level 10"), gated, satisfied);
    }
}
