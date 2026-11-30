package me.mykindos.betterpvp.core.utilities.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** What kind of block a material or block is: ores, logs, crops, redstone, stone, and blocks a player can use. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockKinds {

    /**
     * Checks if the specified material represents an ore.
     *
     * An ore is defined as any material whose name ends with "_ORE"
     * or is specifically the material "GILDED_BLACKSTONE".
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is an ore, otherwise {@code false}
     */
    public static boolean isOre(Material material) {
        return material.name().endsWith("_ORE") || material == Material.GILDED_BLACKSTONE;
    }

    /**
     * Determines whether the given material corresponds to a raw ore type.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is considered a raw ore, otherwise {@code false}
     */
    public static boolean isRawOre(Material material) {
        final Material[] validOreTypes = new Material[]{
                Material.STONE,
                Material.IRON_ORE,
                Material.DEEPSLATE_IRON_ORE,
                Material.GOLD_ORE,
                Material.DEEPSLATE_GOLD_ORE,
        };

        return Arrays.asList(validOreTypes).contains(material);
    }

    /**
     * Determines if the given material represents a type of log in its naming convention.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material's name ends with "_LOG", otherwise {@code false}
     */
    public static boolean isLog(Material material) {
        return material.toString().endsWith("_LOG");
    }

    /**
     * Determines if the given material is a type of non-stripped log.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is a non-stripped log, {@code false} otherwise
     */
    public static boolean isNonStrippedLog(Material material) {
        final Material[] validLogTypes = new Material[]{
                Material.OAK_LOG,
                Material.ACACIA_LOG,
                Material.BIRCH_LOG,
                Material.DARK_OAK_LOG,
                Material.JUNGLE_LOG,
                Material.SPRUCE_LOG,
                Material.CHERRY_LOG,
                Material.MANGROVE_LOG
        };

        return Arrays.asList(validLogTypes).contains(material);
    }

    /**
     * Determines if the specified material is categorized as a type of seed or planting material.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is a seed or planting material, otherwise {@code false}
     */
    public static boolean isSeed(Material material) {
        return material == Material.PUMPKIN_SEEDS || material == Material.MELON_SEEDS
                || material == Material.WHEAT_SEEDS || material == Material.SUGAR_CANE
                || material == Material.POTATO
                || material == Material.WHEAT
                || material == Material.CARROT
                || material == Material.CACTUS
                || material == Material.NETHER_WART_BLOCK
                || material == Material.NETHER_WART
                || material == Material.BEETROOT_SEEDS
                || material == Material.SWEET_BERRIES
                || material == Material.SWEET_BERRY_BUSH;
    }

    /**
     * Determines if the specified block is considered a redstone-related block.
     *
     * @param block the block to check, must not be null
     * @return {@code true} if the block is redstone-related, otherwise {@code false}
     */
    public static boolean isRedstone(Block block) {
        return isRedstone(block.getType());
    }

    /**
     * Determines if the given material is considered a redstone-related block.
     * This includes materials with block data that implement Powerable,
     * AnaloguePowerable, Openable, or Lightable interfaces, as well as
     * the specific REDSTONE_BLOCK material.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is associated with redstone
     *         functionality, otherwise {@code false}
     */
    public static boolean isRedstone(Material material) {
        BlockData blockData = material.createBlockData();
        return blockData instanceof Powerable || blockData instanceof AnaloguePowerable
                || blockData instanceof Openable || blockData instanceof Lightable || material == Material.REDSTONE_BLOCK;
    }
    /**
     * Returns true if the block's material belongs to the stone family
     * (stone variants, deepslate, tuff, nether/end stone, and all natural ore variants).
     *
     * @param type the block to check, must not be null
     * @return {@code true} if the block is stone-family, otherwise {@code false}
     */
    public static boolean isStoneBased(Material type) {
        return STONE_BASED_MATERIALS.contains(type);
    }

    public static boolean isStoneBased(Block type) {
        return isStoneBased(type.getType());
    }

    /**
     *
     */
    public static boolean isStickyBlock(Block block) {
        return isStickyBlock(block.getType());
    }

    /**
     * Determines if the provided material is a sticky block.
     * Sticky blocks are materials like SLIME_BLOCK and HONEY_BLOCK
     * that have sticky properties in the game.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is a sticky block, otherwise {@code false}
     */
    public static boolean isStickyBlock(Material material) {
        return material == Material.SLIME_BLOCK || material == Material.HONEY_BLOCK;
    }

    /**
     * Checks if the specified block is interactable.
     * @param block the block to check, must not be null
     * @return {@code true} if the block is interactable, otherwise {@code false}
     */
    public static boolean isInteractable(Block block) {
        BlockData data = block.getBlockData();
        return data instanceof Openable || data instanceof Powerable || data instanceof AnaloguePowerable
                || data instanceof Lightable;
    }

    public static boolean isPressurePlate(Block block) {
        return block.getType().name().endsWith("_PLATE");
    }

    /**
     * Determines if the specified block is considered a wall. A block is treated as a wall if it satisfies
     * certain conditions based on its surrounding blocks and its relative position.
     *
     * @param block the block to check, must not be null
     * @return {@code true} if the block is considered a wall, otherwise {@code false}
     */
    public static boolean isWall(Block block) {
        boolean relativeNorth = airFoliage(block.getRelative(BlockFace.NORTH));
        boolean relativeSouth = airFoliage(block.getRelative(BlockFace.SOUTH));
        boolean relativeEast = airFoliage(block.getRelative(BlockFace.EAST));
        boolean relativeWest = airFoliage(block.getRelative(BlockFace.WEST));
        return !airFoliage(block) || !airFoliage(block.getRelative(BlockFace.UP))
                || (!relativeWest && !relativeNorth)
                || (!relativeEast && !relativeNorth)
                || (!relativeEast && !relativeSouth)
                || (!relativeWest && !relativeSouth);
    }

    /**
     * Determines if the specified block is considered water or closely related materials.
     *
     * @param block the block to check, must not be null
     * @return {@code true} if the block is of type WATER, BUBBLE_COLUMN, SEAGRASS, TALL_SEAGRASS, KELP, or KELP_PLANT; otherwise {@code false}
     */
    public static boolean isWater(Block block) {
        return block.getType() == Material.WATER
                || block.getType() == Material.BUBBLE_COLUMN
                || block.getType() == Material.SEAGRASS
                || block.getType() == Material.TALL_SEAGRASS
                || block.getType() == Material.KELP
                || block.getType() == Material.KELP_PLANT;
    }

    /**
     * Determines whether the given material is classified as cultivation.
     * Cultivation materials are typically those used for farming or agriculture in the game.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material is considered a cultivation material, otherwise {@code false}
     */
    public static boolean isCultivation(Material material) {
        return material == Material.PUMPKIN_SEEDS || material == Material.MELON_SEEDS
                || material == Material.WHEAT_SEEDS
                || material == Material.SUGAR_CANE
                || material == Material.POTATO
                || material == Material.POTATOES
                || material == Material.CARROT
                || material == Material.CARROTS
                || material == Material.CACTUS
                || material == Material.MELON_STEM
                || material == Material.WHEAT
                || material == Material.PUMPKIN_STEM
                || material == Material.PUMPKIN
                || material == Material.MELON
                || material == Material.NETHER_WART_BLOCK
                || material == Material.NETHER_WART
                || material == Material.BEETROOT
                || material == Material.BEETROOTS
                || material == Material.SWEET_BERRY_BUSH

                || material == Material.SWEET_BERRIES;
    }

    /**
     * Determines whether snow can be placed on the specified block.
     * The method checks various conditions such as whether the block is liquid,
     * the type of block it is, and its usability for placing snow.
     *
     * @param block the block to evaluate for snow placement, must not be null
     * @return {@code true} if snow can be placed on the block, otherwise {@code false}
     */
    public static boolean shouldPlaceSnowOn(Block block) {

        if (block.isLiquid()) return false;

        if (airFoliage(block)) return false;

        if (usable(block)) return false;

        if (isCultivation(block.getType()) || isSeed(block.getType())) return false;

        if (List.of(Material.DIRT_PATH, Material.FARMLAND, Material.RAIL).contains(block.getType())) return false;

        String name = block.getType().name();
        return !name.contains("STAIRS") && !name.contains("CAMPFIRE") && !name.contains("SLAB") && !name.contains("ICE")
                && !name.contains("WIRE") && !name.contains("FENCE");
    }

    /**
     * Determines if the given block is usable.
     * A block is considered usable based on its type and whether it satisfies certain criteria.
     *
     * @param block the block to check, may be {@code null}
     * @return {@code true} if the block is considered usable, otherwise {@code false}
     */
    public static boolean usable(Block block) {
        if (block == null) {
            return false;
        }
        return usable(block.getType());
    }

    /**
     * Determines if the given material is usable, based on its properties or name pattern.
     *
     * A material is considered usable if it is interactable, or if its name contains certain patterns
     * (e.g., "STAIR", "FENCE", "WIRE"), or if it is a type of log.
     *
     * @param mat the material to check, must not be null
     * @return {@code true} if the material is usable, otherwise {@code false}
     */
    public static boolean usable(Material mat) {
        boolean interactable = mat.isInteractable();
        return interactable || mat.name().contains("STAIR") || mat.name().contains("FENCE") || mat.name().contains("WIRE")
                || isLog(mat);
    }

    /**
     * Set of materials considered "stone-family" for mining interactions.
     * Includes base stone variants, deepslate, tuff, nether/end variants, and all ore blocks.
     */
    static final Set<Material> STONE_BASED_MATERIALS = EnumSet.of(
            // Base stone variants
            Material.STONE,
            Material.COBBLESTONE,
            Material.DEEPSLATE,
            Material.COBBLED_DEEPSLATE,
            Material.TUFF,
            Material.ANDESITE,
            Material.GRANITE,
            Material.DIORITE,
            Material.CALCITE,
            Material.DRIPSTONE_BLOCK,
            // Nether variants
            Material.NETHERRACK,
            Material.BLACKSTONE,
            Material.BASALT,
            Material.SMOOTH_BASALT,
            // End
            Material.END_STONE,
            // Overworld ores
            Material.COAL_ORE,
            Material.IRON_ORE,
            Material.COPPER_ORE,
            Material.GOLD_ORE,
            Material.REDSTONE_ORE,
            Material.LAPIS_ORE,
            Material.DIAMOND_ORE,
            Material.EMERALD_ORE,
            // Nether ores
            Material.NETHER_GOLD_ORE,
            Material.NETHER_QUARTZ_ORE,
            Material.GILDED_BLACKSTONE,
            // Deepslate ores
            Material.DEEPSLATE_COAL_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.DEEPSLATE_EMERALD_ORE
    );

    /**
     * Determines if the specified material is solid.
     *
     * @param mat the material to check, must not be null
     * @return {@code true} if the material is solid, otherwise {@code false}
     */
    public static boolean solid(Material mat) {
        return mat.isSolid() || mat == Material.SNOW;
    }

    /**
     * Determines if the given block is solid. A block is considered solid if it is not null
     * and its material type is classified as solid.
     *
     * @param block the block to check, may be null
     * @return {@code true} if the block is solid, otherwise {@code false}
     */
    public static boolean solid(Block block) {
        if (block == null) {
            return false;
        }
        return solid(block.getType());
    }

    /**
     * Determines whether the specified material represents air or foliage.
     * This is done by checking if the material is non-solid.
     *
     * @param mat the material to evaluate, must not be null
     * @return {@code true} if the material is not solid, otherwise {@code false}
     */
    public static boolean airFoliage(Material mat) {
        return !mat.isSolid();
    }

    /**
     * Evaluates whether a block is considered "air foliage" by checking its material property.
     * A block is deemed "air foliage" if it has no solid material.
     *
     * @param block the block to check, can be null
     * @return true if the block is non-null and its material is not solid, false otherwise
     */
    public static boolean airFoliage(Block block) {
        if (block == null) {
            return false;
        }
        return airFoliage(block.getType());
    }
}
