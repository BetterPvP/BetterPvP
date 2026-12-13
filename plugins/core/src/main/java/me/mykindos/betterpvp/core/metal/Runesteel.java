package me.mykindos.betterpvp.core.metal;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Color;
import org.bukkit.Material;

public class Runesteel {

    @Singleton
    public static class Alloy extends me.mykindos.betterpvp.core.recipe.smelting.Alloy {
        @Inject
        Alloy(Runesteel.Ingot ingot) {
            super("Runesteel Alloy", "runesteel", ingot, Color.fromRGB(71, 151, 255), 950f);
        }
    }

    @Singleton
    public static class OreBlock extends MetalBlock {
        @Inject
        OreBlock() {
            super("runeblood_ore", "Runeblood Ore", "runeblood_stone_ore", 3, Material.STONE, Material.DIAMOND_PICKAXE);
        }
    }

    @Singleton
    @ItemKey("core:runeblood_ore")
    public static class OreBlockItem extends MetalBlockItem {
        @Inject
        OreBlockItem() {
            super(translatableName("core.item.runeblood-ore.name"), "runeblood_stone_ore", ItemRarity.MYTHICAL);
        }
    }

    @Singleton
    @ItemKey("core:runeblood_fragment")
    public static class Fragment extends MetalItem {
        @Inject
        Fragment() {
            super(translatableName("core.item.runeblood-fragment.name"), "runeblood_fragment", ItemRarity.MYTHICAL);
        }
    }

    @Singleton
    @ItemKey("core:runesteel_ingot")
    public static class Ingot extends MetalItem {
        @Inject
        Ingot() {
            super(translatableName("core.item.runesteel-ingot.name"), "runesteel_ingot", ItemRarity.MYTHICAL);
        }
    }

    @Singleton
    @ItemKey("core:runesteel_billet")
    public static class Billet extends MetalItem {

        @Inject
        Billet() {
            super(translatableName("core.item.runesteel-billet.name"), "runesteel_billet", ItemRarity.MYTHICAL);
        }
    }

    @Singleton
    public static class Block extends MetalBlock {
        @Inject
        Block() {
            super("runesteel_block", "Steel Block", "runesteel_block", 5, Material.IRON_BLOCK, Material.IRON_PICKAXE);
        }
    }

    @Singleton
    @ItemKey("core:runesteel_block")
    public static class BlockItem extends MetalBlockItem {

        @Inject
        BlockItem() {
            super(translatableName("core.item.runesteel-block.name"), "runesteel_block", ItemRarity.MYTHICAL);
        }
    }

}
