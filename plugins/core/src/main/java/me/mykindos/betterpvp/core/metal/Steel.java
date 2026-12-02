package me.mykindos.betterpvp.core.metal;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Color;
import org.bukkit.Material;

public class Steel {

    @Singleton
    public static class Alloy extends me.mykindos.betterpvp.core.recipe.smelting.Alloy {
        @Inject
        Alloy(Steel.Ingot ingot) {
            super("Steel Alloy", "steel", ingot, Color.fromRGB(117, 117, 117), 950f);
        }
    }

    @Singleton
    @ItemKey("core:steel_ingot")
    public static class Ingot extends MetalItem {
        @Inject
        Ingot() {
            super(translatableName("core.item.steel-ingot.name"), "steel_ingot", ItemRarity.COMMON);
        }
    }

    @Singleton
    public static class Block extends MetalBlock {
        @Inject
        Block() {
            super("steel_block", "Steel Block", "steel_block", 5, Material.IRON_BLOCK, Material.IRON_PICKAXE);
        }
    }

    @Singleton
    @ItemKey("core:steel_block")
    public static class BlockItem extends MetalBlockItem {
        @Inject
        BlockItem() {
            super(translatableName("core.item.steel-block.name"), "steel_block", ItemRarity.COMMON);
        }
    }

}
