package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.DescriptionComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@ItemKey("champions:build_editor")
@Singleton
@FallbackItem(Material.ENCHANTING_TABLE)
public class BuildSelector extends BaseItem {

    @Inject
    BuildSelector() {
        super(translatableName("champions.item.build-editor.name"), ItemStack.of(Material.ENCHANTING_TABLE), ItemGroup.BLOCK, ItemRarity.UNCOMMON);
        addBaseComponent(DescriptionComponent.translatable(1, "champions.item.build-editor.lore"));
    }
}
