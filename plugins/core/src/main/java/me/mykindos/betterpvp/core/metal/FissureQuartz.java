package me.mykindos.betterpvp.core.metal;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Material;

public class FissureQuartz {

    @Singleton
    @ItemKey("core:fissure_quartz")
    public static class Item extends MetalItem {
        @Inject
        Item() {
            super(translatableName("core.item.fissure-quartz.name"), "fissure_quartz", ItemRarity.RARE);
        }
    }

    @Singleton
    public static class Ore extends MetalBlock {
        @Inject
        Ore() {
            super("fissure_quartz_ore", "Fissure Quartz Ore", "fissure_quartz_stone_ore", 3, Material.STONE, Material.IRON_PICKAXE);
        }
    }

    @Singleton
    @ItemKey("core:fissure_quartz_stone_ore")
    public static class OreItem extends MetalBlockItem {
        @Inject
        OreItem() {
            super(translatableName("core.item.fissure-quartz-stone-ore.name"), "fissure_quartz_stone_ore", ItemRarity.RARE);
        }
    }

    @Singleton
    public static class DeepslateOre extends MetalBlock {
        @Inject
        DeepslateOre() {
            super("fissure_quartz_deepslate_ore", "Fissure Quartz Deepslate Ore", "fissure_quartz_deepslate_ore", 4.5, Material.DEEPSLATE, Material.IRON_PICKAXE);
        }
    }

    @Singleton
    @ItemKey("core:fissure_quartz_deepslate_ore")
    public static class DeepslateOreItem extends MetalBlockItem {
        @Inject
        DeepslateOreItem() {
            super(translatableName("core.item.fissure-quartz-deepslate-ore.name"), "fissure_quartz_deepslate_ore", ItemRarity.RARE);
        }
    }

}
