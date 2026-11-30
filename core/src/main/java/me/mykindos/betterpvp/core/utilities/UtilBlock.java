package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Utility class providing various methods for working with blocks, entities, and materials
 * in a Minecraft-like environment. Contains static methods to perform checks, retrieve
 * blocks, manipulate block states, and more.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class UtilBlock {

    /**
     * Checks if the specified player is currently standing in lava.
     *
     * @param player the player to check, must not be null
     * @return {@code true} if the player is in lava, otherwise {@code false}
     */
    public static boolean isInLava(Player player) {

        return player.getLocation().getBlock().getType() == Material.LAVA;
    }

    /**
     * Checks if the specified location is within the "tutorial" world.
     *
     * @param loc the location to check, must not be null
     * @return {@code true} if the location is in the "tutorial" world, otherwise {@code false}
     */
    public static boolean isTutorial(Location loc) {

        return loc.getWorld().getName().equals("tutorial");
    }

    /**
     * Determines if the specified livingEntity is currently in water.
     *
     * This method checks if the livingEntity is submerged in water, swimming,
     * or standing in a block that is waterlogged.
     *
     * @param livingEntity the livingEntity to check, must not be null
     * @return {@code true} if the livingEntity is in water, swimming, or in a waterlogged block; {@code false} otherwise
     */
    public static boolean isInWater(LivingEntity livingEntity) {
        Block block = livingEntity.getLocation().getBlock();

        return isWater(block) || livingEntity.isSwimming() || (block.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged());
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
     * Checks if the specified block is interactable.
     * @param block the block to check, must not be null
     * @return {@code true} if the block is interactable, otherwise {@code false}
     */
    public static boolean isInteractable(Block block) {
        BlockData data = block.getBlockData();
        return data instanceof Openable || data instanceof Powerable || data instanceof AnaloguePowerable
                || data instanceof Lightable;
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
     * Determines if the given material represents a type of log in its naming convention.
     *
     * @param material the material to check, must not be null
     * @return {@code true} if the material's name ends with "_LOG", otherwise {@code false}
     */
    public static boolean isLog(Material material) {
        return material.toString().endsWith("_LOG");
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
     * Checks if the given entity is currently standing on a block of the specified material.
     *
     * @param ent the entity to check
     * @param material the material to compare with the block the entity is standing on
     * @return true if the entity is standing on a block of the specified material, false otherwise
     */
    public static boolean isStandingOn(Entity ent, Material material) {
        return isStandingOn(ent, material.name());
    }

    /**
     * Checks if the given entity is standing on a specific material (block type).
     * For players, the method utilizes the bounding box of the entity to perform a precise
     * grid-based check beneath their feet. For other entities, it only checks if the entity
     * is on the ground.
     *
     * @param ent The entity to check. This can be a player or any other entity.
     * @param material The name of the material (block type) to check for, case-insensitive.
     * @return true if the entity is standing on the specified material, or for other entities
     *         if they are on the ground; false otherwise.
     */
    public static boolean isStandingOn(Entity ent, String material) {
        if (!(ent instanceof Player player)) {
            return ent.isOnGround();
        }

        final World world = player.getWorld();
        final BoundingBox reference = player.getBoundingBox();

        // Create a thin slice below the player's feet to check for collision
        final BoundingBox collisionBox = reference.clone().shift(0, -0.05, 0);
        collisionBox.expand(0, 0.05, 0); // Make it a bit thicker downward so we catch slight variations

        // Define how many points to check along each axis
        final int checkPointsX = 3; // Check left, center, right
        final int checkPointsZ = 3; // Check front, center, back

        // Calculate step sizes for X and Z axes
        final double stepX = (reference.getMaxX() - reference.getMinX()) / (checkPointsX - 1);
        final double stepZ = (reference.getMaxZ() - reference.getMinZ()) / (checkPointsZ - 1);

        // Check a grid of points under the player's hitbox for more accurate detection
        for (int ix = 0; ix < checkPointsX; ix++) {
            for (int iz = 0; iz < checkPointsZ; iz++) {
                double x = reference.getMinX() + (stepX * ix);
                double z = reference.getMinZ() + (stepZ * iz);

                Block block = new Location(world, x, reference.getMinY() - 0.05, z).getBlock();
                if (block.getType().name().toLowerCase().contains(material.toLowerCase()) &&
                        BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Determines if the entity associated with the provided UUID is grounded.
     *
     * @param uuid the UUID of the entity to check, must not be null
     * @return {@code true} if the entity is grounded, otherwise {@code false}
     * @throws RuntimeException if the entity with the specified UUID does not exist
     */
    public static boolean isGrounded(UUID uuid) {
        Entity entity = Bukkit.getEntity(uuid);
        if (entity != null) {
            return isGrounded(entity);
        }

        throw new RuntimeException("Entity with UUID " + uuid + " does not exist");
    }

    /**
     * Determines if the specified entity is considered "grounded," meaning it is
     * in contact with the ground or a block. This method delegates to {@link #isGrounded(Entity, int)}
     * with the default number of blocks to check set to 1.
     *
     * @param ent the entity to check, must not be null
     * @return {@code true} if the entity is considered grounded, {@code false} otherwise
     */
    public static boolean isGrounded(Entity ent) {
        return isGrounded(ent, 1);
    }

    /**
     * Determines whether the specified entity is considered grounded within a certain number of blocks below it.
     * This takes into account whether the entity is a player or another type of entity.
     *
     * @param ent the entity to check, must not be null
     * @param numBlocks the number of blocks below the entity to check for ground support
     * @return {@code true} if the entity is considered grounded, otherwise {@code false}
     */
    public static boolean isGrounded(Entity ent, int numBlocks) {
        if (!(ent instanceof Player player)) {
            return ent.isOnGround();
        }

        final World world = player.getWorld();
        final BoundingBox reference = player.getBoundingBox();

        for (int i = 0; i < numBlocks; i++) {
            final BoundingBox collisionBox = reference.clone().shift(0, -0.1 - i, 0);
            Block block = new Location(world, reference.getMinX(), reference.getMinY() - 0.1 - i, reference.getMinZ()).getBlock();
            if (solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

            block = new Location(world, reference.getMinX(), reference.getMinY() - 0.1 - i, reference.getMaxZ()).getBlock();
            if (solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

            block = new Location(world, reference.getMaxX(), reference.getMinY() - 0.1 - i, reference.getMinZ()).getBlock();
            if (solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

        }

        final BoundingBox collisionBox = reference.clone().shift(0, -0.1, 0);
        Block block = new Location(world, reference.getMaxX(), reference.getMinY() - 0.1, reference.getMaxZ()).getBlock();
        return solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block);

    }

    /**
     * Sets the type of block at the specified location to the given material.
     *
     * @param loc the location where the block type should be set, must not be null
     * @param m the material to set the block to, must not be null
     */
    public static void setBlock(Location loc, Material m) {
        loc.getWorld().getBlockAt(loc).setType(m);
    }

    /**
     *
     */
    public static boolean abilityCheck(Block block) {
        if (block == null) {
            return true;
        }

        return !block.getType().toString().contains("_DOOR") && block.getType() != Material.CHEST && block.getType() != Material.TRAPPED_CHEST
                && block.getType() != Material.ANVIL;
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
                || UtilBlock.isLog(mat);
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
     * Determines if the specified entity is currently in a liquid. Liquid is
     * considered to be water, lava, or a bubble column.
     *
     * @param ent the entity to check, must not be null
     * @return {@code true} if the entity is in water, lava, or a bubble column;
     *         {@code false} otherwise
     */
    public static boolean isInLiquid(Entity ent) {
        if (ent instanceof Player player) {
            return isInWater(player) || isInLava(player) || ent.isInBubbleColumn();
        } else {
            return ent.isInWater() || ent.isInLava() || ent.isInBubbleColumn();
        }
    }

    /**
     * Determines if the specified block is considered a wall. A block is treated as a wall if it satisfies
     * certain conditions based on its surrounding blocks and its relative position.
     *
     * @param block the block to check, must not be null
     * @return {@code true} if the block is considered a wall, otherwise {@code false}
     */
    public static boolean isWall(Block block) {
        boolean relativeNorth = UtilBlock.airFoliage(block.getRelative(BlockFace.NORTH));
        boolean relativeSouth = UtilBlock.airFoliage(block.getRelative(BlockFace.SOUTH));
        boolean relativeEast = UtilBlock.airFoliage(block.getRelative(BlockFace.EAST));
        boolean relativeWest = UtilBlock.airFoliage(block.getRelative(BlockFace.WEST));
        return !UtilBlock.airFoliage(block) || !UtilBlock.airFoliage(block.getRelative(BlockFace.UP))
                || (!relativeWest && !relativeNorth)
                || (!relativeEast && !relativeNorth)
                || (!relativeEast && !relativeSouth)
                || (!relativeWest && !relativeSouth);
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

    public static void playBlockEffect(@NotNull Block block, @NotNull BlockData data) {
        BlockEffects.broadcast(block, data);
    }

    /**
     * The same break particles and sound as {@link #playBlockEffect(Block, BlockData)}, sent to one player instead of
     * broadcast to everyone nearby.
     * <p>
     * Needed wherever a block's state is per viewer: broadcasting a break announces it to players for whom that block
     * never changed, and they would see a block shatter and stay standing. The level-event ids are identical, so a
     * targeted break is indistinguishable from a broadcast one to the player who caused it.
     *
     * @param player the only player who should see and hear it
     * @param block  the block being broken
     * @param data   the block data to shatter — captured before the change, since the block may already have moved on
     */
    public static void playBlockEffect(@NotNull Player player, @NotNull Block block, @NotNull BlockData data) {
        BlockEffects.send(player, block, data);
    }

    /**
     * Breaks the given block as if the player mined it. Fires {@link BlockBreakEvent}
     * via {@link Player#breakBlock(Block)}, which respects vanilla protections, drops items naturally,
     * and applies tool durability. On success, plays the vanilla block-break particle and sound effect
     * via the same NMS {@code levelEvent} call.
     *
     * @param player the player breaking the block
     * @param block  the block to break
     * @return {@code true} if the block was broken; {@code false} if cancelled or already air
     */
    public static boolean breakBlock(@NotNull Player player, @NotNull Block block) {
        if (block.getType().isAir()) return false;
        // Capture state BEFORE the block is broken — it becomes air after Player#breakBlock.
        final BlockData data = block.getBlockData();
        final boolean broken = player.breakBlock(block);
        if (broken) {
            playBlockEffect(block, data);
        }
        return broken;
    }

    public static boolean isPressurePlate(Block block) {
        return block.getType().name().endsWith("_PLATE");
    }

    /**
     * Set of materials considered "stone-family" for mining interactions.
     * Includes base stone variants, deepslate, tuff, nether/end variants, and all ore blocks.
     */
    private static final Set<Material> STONE_BASED_MATERIALS = EnumSet.of(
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
     * Scans a {@code (2*radius+1)^3} cube around {@code center} and returns {@code true}
     * if the fraction of stone-based blocks is at least {@code threshold}.
     *
     * @param center    the center location, must not be null
     * @param radius    the scan radius (half-extent per axis)
     * @param threshold the minimum fraction of stone-based blocks required (0.0–1.0)
     * @return {@code true} if the stone-based fraction meets the threshold
     */
    public static boolean isUnderground(Location center, int radius, double threshold) {
        int total = 0;
        int stoneCount = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block block = center.getWorld().getBlockAt(
                            center.getBlockX() + dx,
                            center.getBlockY() + dy,
                            center.getBlockZ() + dz);
                    total++;
                    if (isStoneBased(block.getType())) {
                        stoneCount++;
                    }
                }
            }
        }
        if (total == 0) return false;
        return (double) stoneCount / total >= threshold;
    }

    /**
     * Convenience overload that checks whether a location is underground using
     * a radius of 2 and a threshold of 0.55 (55% of the surrounding volume must be stone-based).
     *
     * @param center the center location, must not be null
     * @return {@code true} if the location is considered underground
     */
    public static boolean isUnderground(Location center) {
        return isUnderground(center, 3, 0.35);
    }

}
