package me.mykindos.betterpvp.core.interaction.context;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.UUID;

/**
 * Built-in meta keys for input properties.
 * These are populated by the InteractionListener when specific inputs trigger interactions.
 * <p>
 * <b>Important:</b> All InputMeta keys are <b>execution-scoped</b>, meaning they are cleared
 * at the start of each interaction execution and only valid within the same execution.
 * This prevents values from one interaction (e.g., DAMAGE_DEALT) bleeding into another
 * interaction (e.g., HOLD_RIGHT_CLICK) within the same chain.
 * <p>
 * Use {@link InteractionContext#get(ExecutionKey)} to read these values and
 * {@link InteractionContext#has(ExecutionKey)} to check if they are set.
 * <p>
 * For example, when DAMAGE_DEALT triggers an interaction, the listener populates
 * {@link #DAMAGE_EVENT}, {@link #TARGET}, and {@link #DAMAGE_AMOUNT}.
 */
public final class InputMeta {

    private InputMeta() {} // Utility class

    // ==================== Damage Input Properties ====================
    // Populated when DAMAGE_DEALT or DAMAGE_TAKEN inputs trigger

    /**
     * The custom DamageEvent that triggered this interaction.
     * Available for: DAMAGE_DEALT, DAMAGE_TAKEN (when using custom damage system)
     */
    public static final ExecutionKey<DamageEvent> DAMAGE_EVENT = ExecutionKey.of("input.damage_event");

    /**
     * The entity that was damaged.
     * Available for: DAMAGE_DEALT, DAMAGE_TAKEN
     */
    public static final ExecutionKey<LivingEntity> TARGET = ExecutionKey.of("input.target");

    /**
     * The entity that dealt the damage.
     * Available for: DAMAGE_DEALT, DAMAGE_TAKEN
     */
    public static final ExecutionKey<LivingEntity> DAMAGER = ExecutionKey.of("input.damager");

    /**
     * The amount of damage dealt.
     * Available for: DAMAGE_DEALT, DAMAGE_TAKEN
     */
    public static final ExecutionKey<Double> DAMAGE_AMOUNT = ExecutionKey.ofDouble("input.damage_amount");

    /**
     * The final damage after modifiers.
     * Available for: DAMAGE_DEALT, DAMAGE_TAKEN
     */
    public static final ExecutionKey<Double> FINAL_DAMAGE = ExecutionKey.ofDouble("input.final_damage");

    // ==================== Click Input Properties ====================
    // Populated when a click on a block triggers a click input

    /**
     * The block that was clicked. Absent for a click in the air.
     * Available for: LEFT_CLICK, RIGHT_CLICK, SHIFT_LEFT_CLICK, SHIFT_RIGHT_CLICK
     */
    public static final ExecutionKey<Block> CLICKED_BLOCK = ExecutionKey.of("input.clicked_block");

    // ==================== Kill Input Properties ====================
    // Populated when KILL input triggers

    /**
     * The entity that was killed.
     * Available for: KILL
     */
    public static final ExecutionKey<LivingEntity> KILLED_ENTITY = ExecutionKey.of("input.killed_entity");

    /**
     * The player who got the kill.
     * Available for: KILL
     */
    public static final ExecutionKey<Player> KILLER = ExecutionKey.of("input.killer");

    // ==================== Location Input Properties ====================
    // Populated for location-based inputs

    /**
     * The target location for the interaction.
     * Available for: Various inputs that involve targeting a location
     */
    public static final ExecutionKey<Location> TARGET_LOCATION = ExecutionKey.of("input.target_location");

    /**
     * The origin location where the interaction started.
     * Available for: Various inputs
     */
    public static final ExecutionKey<Location> ORIGIN_LOCATION = ExecutionKey.of("input.origin_location");

    // ==================== Sneak Input Properties ====================
    // Populated when SNEAK_START or SNEAK_END inputs trigger

    /**
     * Whether the player is currently sneaking.
     * Available for: SNEAK_START, SNEAK_END
     */
    public static final ExecutionKey<Boolean> IS_SNEAKING = ExecutionKey.ofBoolean("input.is_sneaking");

    // ==================== Projectile Input Properties ====================
    // Populated when PROJECTILE_LAUNCH, PROJECTILE_HIT or BOW_SHOOT inputs trigger

    /**
     * The projectile that was launched, hit something, or was shot from a bow.
     * Available for: PROJECTILE_LAUNCH, PROJECTILE_HIT, BOW_SHOOT
     */
    public static final ExecutionKey<Projectile> PROJECTILE = ExecutionKey.of("input.projectile");

    /**
     * The entity that launched the projectile.
     * Available for: PROJECTILE_LAUNCH, PROJECTILE_HIT, BOW_SHOOT
     */
    public static final ExecutionKey<LivingEntity> SHOOTER = ExecutionKey.of("input.shooter");

    /**
     * The ProjectileLaunchEvent that triggered this interaction. Interactions may cancel it.
     * Available for: PROJECTILE_LAUNCH
     */
    public static final ExecutionKey<ProjectileLaunchEvent> PROJECTILE_LAUNCH_EVENT = ExecutionKey.of("input.projectile_launch_event");

    /**
     * The ProjectileHitEvent that triggered this interaction.
     * Available for: PROJECTILE_HIT
     */
    public static final ExecutionKey<ProjectileHitEvent> PROJECTILE_HIT_EVENT = ExecutionKey.of("input.projectile_hit_event");

    /**
     * The living entity hit by a projectile. Absent when it hit a block or a non-living entity.
     * Available for: PROJECTILE_HIT
     */
    public static final ExecutionKey<LivingEntity> PROJECTILE_HIT_ENTITY = ExecutionKey.of("input.projectile_hit_entity");

    /**
     * The block hit by a projectile. Absent when it hit an entity.
     * Available for: PROJECTILE_HIT
     */
    public static final ExecutionKey<Block> PROJECTILE_HIT_BLOCK = ExecutionKey.of("input.projectile_hit_block");

    /**
     * The location where a projectile hit.
     * Available for: PROJECTILE_HIT
     */
    public static final ExecutionKey<Location> PROJECTILE_HIT_LOCATION = ExecutionKey.of("input.projectile_hit_location");

    // ==================== Bow Input Properties ====================
    // Populated when BOW_DRAW or BOW_SHOOT inputs trigger

    /**
     * The bow or crossbow being drawn or shot.
     * Available for: BOW_DRAW, BOW_SHOOT
     */
    public static final ExecutionKey<ItemStack> BOW = ExecutionKey.of("input.bow");

    /**
     * The arrow item about to be used, or used, by the bow.
     * Available for: BOW_DRAW, BOW_SHOOT (when the shot consumed an item)
     */
    public static final ExecutionKey<ItemStack> ARROW_ITEM = ExecutionKey.of("input.arrow_item");

    /**
     * How far the bow was drawn, from 0 to 1.
     * Available for: BOW_SHOOT
     */
    public static final ExecutionKey<Double> BOW_FORCE = ExecutionKey.ofDouble("input.bow_force");

    /**
     * The EntityShootBowEvent that triggered this interaction. Interactions may cancel it or swap its projectile.
     * Available for: BOW_SHOOT
     */
    public static final ExecutionKey<EntityShootBowEvent> BOW_SHOOT_EVENT = ExecutionKey.of("input.bow_shoot_event");

    // ==================== Drop Input Properties ====================
    // Populated when DROP_ITEM input triggers

    /**
     * The item entity that was dropped. The drop is cancelled when an interaction ran, so it never lands.
     * Available for: DROP_ITEM
     */
    public static final ExecutionKey<Item> DROPPED_ITEM = ExecutionKey.of("input.dropped_item");

    // ==================== Running Interaction Properties ====================
    // Populated automatically for Running interactions

    /**
     * Set to true only during the first execution of a Running interaction.
     * Use {@code context.has(InputMeta.FIRST_RUN)} to check if this is the first execution.
     * Available for: Running interactions (first tick only)
     */
    public static final ExecutionKey<Boolean> FIRST_RUN = ExecutionKey.ofBoolean("input.first_run");

    /**
     * Set to true only during the last execution of a Running interaction (before timeout).
     * Use {@code context.has(InputMeta.LAST_RUN)} to check if this is the final execution.
     * Available for: Running interactions (last tick only, when next tick would timeout)
     */
    public static final ExecutionKey<Boolean> LAST_RUN = ExecutionKey.ofBoolean("input.last_run");

    // ==================== Block Break Input Properties ====================
    // Populated when BLOCK_BREAK input triggers

    /**
     * The block that was broken.
     * Available for: BLOCK_BREAK
     */
    public static final ExecutionKey<Block> BROKEN_BLOCK = ExecutionKey.of("input.broken_block");

    /**
     * The BlockBreakEvent that triggered this interaction.
     * Interactions may cancel this event to handle breaking themselves.
     * Available for: BLOCK_BREAK
     */
    public static final ExecutionKey<BlockBreakEvent> BLOCK_BREAK_EVENT = ExecutionKey.of("input.block_break_event");

    // ==================== Free-to-Use Properties ====================

    public static final ExecutionKey<Set<UUID>> DAMAGED_ENTITIES = ExecutionKey.ofSet("damaged_entities");

}
