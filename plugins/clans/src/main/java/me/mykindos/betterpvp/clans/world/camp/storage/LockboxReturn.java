package me.mykindos.betterpvp.clans.world.camp.storage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChests;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureContents;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.StructureStorage;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.schematic.LayerPlan;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Puts the items a camp has saved in a Storehouse's lockbox into that Storehouse's chests when the camp opens. What
 * does not fit stays saved for the next time it opens, and drops if the Storehouse is demolished first.
 */
@Singleton
public class LockboxReturn implements WorldContent, StructureContents {

    private final CampStore store;
    private final ConstructionSites sites;
    private final StructureShapes shapes;
    private final ResourceChests resourceChests;

    @Inject
    LockboxReturn(@NotNull CampStore store, @NotNull ConstructionSites sites, @NotNull StructureShapes shapes,
                  @NotNull ResourceChests resourceChests) {
        this.store = store;
        this.sites = sites;
        this.shapes = shapes;
        this.resourceChests = resourceChests;
    }

    @Override
    public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
        sites.worksite(world).ifPresent(worksite -> {
            final long clanId = worksite.getKey().getOwnerId();
            store.cached(clanId).ifPresent(camp -> {
                for (PlacedStructure structure : worksite.getHolding().getStructures()) {
                    if (camp.getLockboxes().containsKey(structure.getId())) {
                        fill(world, camp, structure);
                        store.changed(clanId);
                    }
                }
            });
        });
    }

    private void fill(@NotNull World world, @NotNull Camp camp, @NotNull PlacedStructure structure) {
        List<ItemStack> items = items(camp.getLockboxes().remove(structure.getId()));
        for (StructureStorage.Slot slot : slots(world, camp, structure)) {
            final Inventory chest = StructureStorage.inventory(world, slot);
            if (chest != null && !items.isEmpty()) {
                items = new ArrayList<>(chest.addItem(items.toArray(ItemStack[]::new)).values());
                StructureStorage.capture(world, structure, slot);
            }
        }
        if (!items.isEmpty()) {
            camp.getLockboxes().put(structure.getId(), items.stream().map(StructureStorage::encode).toList());
        }
    }

    /** The containers members can open. A resource chest only takes deposits. */
    private @NotNull List<StructureStorage.Slot> slots(@NotNull World world, @NotNull Camp camp,
                                                       @NotNull PlacedStructure structure) {
        final List<CampChest> deposits = resourceChests.chests(camp.getHolding(), world);
        return shapes.placementOf(world, structure).stream()
                .flatMap(placement -> StructureStorage.slots(placement, LayerPlan.of(placement.getSchematic())).stream())
                .filter(slot -> deposits.stream().noneMatch(chest ->
                        chest.isAt(world.getBlockAt(slot.getX(), slot.getY(), slot.getZ()))))
                .toList();
    }

    @Override
    public void drop(@NotNull SiteKey site, @NotNull PlacedStructure structure, @NotNull Location at) {
        store.cached(site.getOwnerId()).ifPresent(camp -> {
            final List<String> saved = camp.getLockboxes().remove(structure.getId());
            if (saved != null) {
                items(saved).forEach(item -> at.getWorld().dropItemNaturally(at, item));
                store.changed(site.getOwnerId());
            }
        });
    }

    private static @NotNull List<ItemStack> items(@NotNull List<String> saved) {
        return saved.stream().map(StructureStorage::decode).filter(Objects::nonNull).toList();
    }
}
