package me.mykindos.betterpvp.core.item.component.impl.access;

import me.mykindos.betterpvp.core.access.AccessRequirement;
import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.AbstractItemComponent;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.item.component.LoreComponent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Declares which {@link AccessScope}s are enforced for this item and renders requirement lore lines.
 *
 * <p>Lore rendering note: {@link LoreComponent#getLines(ItemInstance)} does not receive a Player
 * reference. Tracing the call chain confirms this signature is fixed (it is called from
 * {@code ItemLoreRenderer} which has no viewer). Therefore this component renders requirement
 * text without ✓/✗ satisfaction indicators; denial feedback is handled by the access listeners
 * at interaction time instead.</p>
 */
public class RestrictedAccessComponent extends AbstractItemComponent implements LoreComponent {

    private final Set<AccessScope> enforcedScopes;
    private final ItemAccessService accessService;
    private final ItemRegistry itemRegistry;

    /** Built by {@link RestrictedAccess}, which supplies the services. */
    RestrictedAccessComponent(Set<AccessScope> enforcedScopes, ItemAccessService accessService,
                              ItemRegistry itemRegistry) {
        super("restricted_access");
        this.enforcedScopes = Set.copyOf(enforcedScopes);
        this.accessService = accessService;
        this.itemRegistry = itemRegistry;
    }

    public Set<AccessScope> getEnforcedScopes() {
        return enforcedScopes;
    }

    @Override
    public ItemComponent copy() {
        return new RestrictedAccessComponent(enforcedScopes, accessService, itemRegistry);
    }

    @Override
    public List<Component> getLines(ItemInstance item) {
        NamespacedKey nsk = itemRegistry.getKey(item.getBaseItem());
        if (nsk == null) {
            return List.of();
        }

        Key key = Key.key(nsk.namespace(), nsk.getKey());

        // No Player available at lore-render time — render requirement text without ✓/✗.
        // Satisfaction indicators are provided at interaction time via listener denial messages.
        List<AccessRequirement> requirements = accessService.getRequirements(null, key);
        if (requirements.isEmpty()) {
            return List.of();
        }

        List<Component> lines = new ArrayList<>();
        for (AccessRequirement req : requirements) {
            boolean intersects = req.gatedScopes().stream().anyMatch(enforcedScopes::contains);
            if (!intersects) continue;
            lines.add(req.lore().colorIfAbsent(NamedTextColor.RED));
        }
        return lines;
    }

    /**
     * Render priority sits just below rarity tag (which uses -1 in InteractionContainerComponent).
     * Using -2 places this above rarity but below standard descriptions.
     */
    @Override
    public int getRenderPriority() {
        return Integer.MAX_VALUE;
    }
}
