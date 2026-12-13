package me.mykindos.betterpvp.progression.profession.fishing.bait;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccess;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.fishing.bait.ability.EventBaitAbility;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * Event Bait item that provides special effects when fishing.
 */
@Singleton
@ItemKey("progression:event_bait")
public class EventBaitItem extends BaitItem {

    /**
     * Creates a new event bait item
     *
     * @param progression The progression instance
     * @param ability The event bait ability
     * @param loreRenderer The lore renderer
     */
    @Inject
    public EventBaitItem(Progression progression, EventBaitAbility ability, RestrictedAccess restrictedAccess) {
        super(progression, translatableName("progression.item.event-bait.name"),
                new ItemStack(Material.LIGHT_BLUE_GLAZED_TERRACOTTA), ItemRarity.RARE, ability, restrictedAccess);
        addBaseComponent(restrictedAccess.component(Set.of(AccessScope.CRAFT)));
    }
} 