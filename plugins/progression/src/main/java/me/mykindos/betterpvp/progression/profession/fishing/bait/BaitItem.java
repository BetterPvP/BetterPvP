package me.mykindos.betterpvp.progression.profession.fishing.bait;

import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemRarity;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccess;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.fishing.bait.ability.BaitAbility;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * Base class for all bait items.
 * Manages configuration and ability integration.
 */
public abstract class BaitItem extends BaseItem implements Reloadable {

    private final BPvPPlugin plugin;
    private final BaitAbility ability;
    
    /**
     * Creates a new bait item
     *
     * @param name    The name of the item
     * @param model   The item model
     * @param rarity  The item rarity
     * @param ability The bait ability
     */
    protected BaitItem(BPvPPlugin plugin, Component name, ItemStack model, ItemRarity rarity, BaitAbility ability,
                       RestrictedAccess restrictedAccess) {
        super(name, model, ItemGroup.TOOL, rarity);
        this.ability = ability;
        this.plugin = plugin;
        
        // Add the ability to the item
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, ability)
                .build());

        // Gate crafting behind the Expert Baiter skill via ExpertBaiterAccessProvider.
        addBaseComponent(restrictedAccess.component(Set.of(AccessScope.CRAFT)));
    }
    
    @Override
    public void reload() {
        // Load configuration for the bait ability
        final Config config = Config.item(plugin, this);
        ability.setRadius(config.getConfig("radius", 5.0, Double.class));
        ability.setMultiplier(config.getConfig("multiplier", 1.0, Double.class));
        ability.setDuration(config.getConfig("duration", 180L, Long.class));
    }
} 