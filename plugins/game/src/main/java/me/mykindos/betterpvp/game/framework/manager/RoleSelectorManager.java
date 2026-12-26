package me.mykindos.betterpvp.game.framework.manager;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.builds.screen.BuildExtra;
import me.mykindos.betterpvp.champions.champions.builds.screen.SkillScreens;
import me.mykindos.betterpvp.champions.champions.npc.KitSelector;
import me.mykindos.betterpvp.champions.champions.npc.KitSelectorListener;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayout;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutManager;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.gui.hotbar.HotBarEditor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Keeps track of selected kits
 */
@CustomLog
@Singleton
public class RoleSelectorManager {

    @Getter
    private final Map<UUID, Role> selectedRoles = new HashMap<>();
    @Getter
    private final Multimap<MappedWorld, KitSelector> kitSelectors = ArrayListMultimap.create();
    private final SkillScreens skillScreens;
    private final KitSelectorListener kitSelectorListener;

    @Inject
    RoleSelectorManager(SkillScreens skillScreens, KitSelectorListener kitSelectorListener) {
        this.skillScreens = skillScreens;
        this.kitSelectorListener = kitSelectorListener;
    }

    public void selectRole(Player player, Role role) {
        if (role == null) {
            selectedRoles.remove(player.getUniqueId());
        } else {
            selectedRoles.put(player.getUniqueId(), role);
        }
    }

    public Role getRole(Player player) {
        return selectedRoles.getOrDefault(player.getUniqueId(), Role.KNIGHT);
    }

    /**
     * Creates and spawns role selectors in the map
     * @param map the map
     * @return a list of spawned role selectors
     */
    public List<KitSelector> createKitSelectors(MappedWorld map, InventoryProvider inventoryProvider, HotBarLayoutManager hotBarLayoutManager, ItemFactory itemFactory) {
        // Clear previous selectors
        clearSelectors(map);
        List<KitSelector> selectors = new ArrayList<>();

        // Spawn selector for each role
        for (Role role : Role.values()) {
            // Try different naming patterns for finding the region
            List<PerspectiveRegion> regions = findKitSelectorRegion(map, role);

            if (regions.isEmpty()) {
                log.warn("No region found for kit selector {}", role.name()).submit();
                continue;
            }

            for (PerspectiveRegion region : regions) {
                Location location = region.getLocation();
                // Create the selector, make sure they can edit their hotbar
                KitSelector selector = new KitSelector(kitSelectorListener, role, false, true);
                selector.setBuildExtra(hotbarExtra(role, inventoryProvider, hotBarLayoutManager, itemFactory));

                // Spawn it and log it
                selector.spawn(location);
                selectors.add(selector);
                log.info("Spawned selector for kit {} at {}", role.name(), location).submit();
            }
        }

        kitSelectors.putAll(map, selectors);

        return selectors;
    }

    /**
     * The hotbar button on each build of a kit selector's class screen. Saving the layout returns the player to that
     * class screen.
     */
    private BuildExtra hotbarExtra(Role role, InventoryProvider inventoryProvider, HotBarLayoutManager hotBarLayoutManager,
                                   ItemFactory itemFactory) {
        return new BuildExtra("button/hotbar", "game.menu.hotbar.edit.name", (player, build) -> {
            final HotBarLayout layout = Objects.requireNonNull(hotBarLayoutManager.getLayout(player, build));
            new HotBarEditor(role, layout, hotBarLayoutManager, itemFactory, null, saved -> {
                inventoryProvider.refreshInventory(saved);
                skillScreens.openClass(saved, role, hotbarExtra(role, inventoryProvider, hotBarLayoutManager, itemFactory));
            }).show(player);
        });
    }

    private List<PerspectiveRegion> findKitSelectorRegion(MappedWorld world, Role role) {
        String regionName = "kit_selector_" + role.getName().toLowerCase();
        return world.findRegion(regionName, PerspectiveRegion.class).toList();
    }

    /**
     * Clears all spawned selectors
     */
    public void clearSelectors(MappedWorld world) {
        for (KitSelector selector : kitSelectors.removeAll(world)) {
            selector.remove();
        }
    }

}
