package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import me.mykindos.betterpvp.core.block.SmartBlockBreakOverride;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.block.SmartBlockOverrides;
import me.mykindos.betterpvp.core.framework.blockbreak.ToolMiningSpeed;
import me.mykindos.betterpvp.core.framework.blockbreak.resolver.BlockBreakResolver;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakProperties;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumSet;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Answers "would this dig break the block in one tick?", the vanilla way (Minecraft Wiki "Breaking"), and remembers
 * the answer per (block, tool) so the packet thread can predict a repeat without the main-thread-only resolver.
 */
final class InstantBreakOracle {

    /** Outcome of a main-thread instant re-check; see {@link #resolve}. */
    enum Decision { INSTANT, NOT_INSTANT, UNBREAKABLE }

    /** Soft cap for {@link #verdicts}; cleared wholesale when exceeded (entries are cheap to rebuild). */
    private static final int CACHE_MAX = 2048;

    /**
     * Vanilla blocks that carry custom blocks: barriers for furniture and note blocks for custom note blocks. Their
     * true break behaviour lives behind the main-thread-only smart factory, so the netty vanilla estimate
     * ({@link #estimatesInstantVanilla}) never guesses for them and they take the cache/tick path instead.
     */
    private static final Set<Material> CARRIER_MATERIALS = EnumSet.of(Material.BARRIER, Material.NOTE_BLOCK);

    private final BlockBreakResolver resolver;
    private final SmartBlockFactory smartBlockFactory;

    /**
     * Main-thread-written, netty-read verdict cache: was the last resolve of
     * {@code (block Material, tool Material)} an instant break? Lets the packet
     * thread flip the client to AIR immediately for repeats (mining a vein,
     * clearing similar blocks) without touching the main-thread-only resolver.
     * A {@code true} entry is always re-validated on the main thread before the
     * authoritative break commits, so a stale entry only costs a brief flicker
     * and self-heals on the next resolve. Keyed by packed Material ordinals.
     */
    private final ConcurrentHashMap<Long, Boolean> verdicts = new ConcurrentHashMap<>();

    InstantBreakOracle(BlockBreakResolver resolver, SmartBlockFactory smartBlockFactory) {
        this.resolver = resolver;
        this.smartBlockFactory = smartBlockFactory;
    }

    /** Packs two {@link Material} ordinals into a long so the netty lookup allocates nothing. */
    private static long key(Material block, Material tool) {
        return ((long) block.ordinal() << 32) | (tool.ordinal() & 0xffffffffL);
    }

    void record(Material block, Material tool, boolean instant) {
        if (block.isAir()) return;
        if (verdicts.size() >= CACHE_MAX) verdicts.clear();
        verdicts.put(key(block, tool), instant);
    }

    /**
     * The cached main-thread verdict for this (block, tool) pair, or {@code null}
     * if it has never been resolved. A non-null value is authoritative and
     * <i>overrides</i> the off-thread vanilla estimate — so once a pair is known
     * to be non-instant (custom rule/tool the estimate can't see) the estimate
     * stops re-triggering a flicker every hit.
     */
    Boolean cached(Material block, Material tool) {
        return verdicts.get(key(block, tool));
    }

    /**
     * The main thread's authoritative answer to "would this break instantly right now?". It uses the same formula
     * as the tick, progress per tick = break speed / (tick divisor x hardness) x player state, and the two must
     * agree. A packet-thread prediction is checked against it before the irreversible break, and the answer is
     * cached, so a stale entry corrects itself. It calls the resolver and the smart-block factory, so it runs on the
     * main thread only.
     */
    Decision resolve(Player player, Block block, ItemStack held) {
        final SmartBlockBreakOverride smartOverride =
                SmartBlockOverrides.resolve(smartBlockFactory, block, player, held);
        final boolean smart = !block.getType().isAir() && smartBlockFactory.isSmartBlock(block);
        final OptionalDouble smartHardness = smartOverride.hardness();

        if (smartHardness.isEmpty() && block.getType().isAir()) {
            return Decision.UNBREAKABLE;
        }

        final BlockBreakProperties props = resolver.resolve(player, block, held);
        if (!props.isBreakable()) {
            return Decision.UNBREAKABLE;
        }

        final float hardness = smartHardness.isPresent()
                ? (float) smartHardness.getAsDouble()
                : block.getType().getHardness();
        if (hardness < 0f) {
            return Decision.UNBREAKABLE;
        }

        if (hardness == 0f || isCreativeInstant(player, held)) {
            if (!smart) record(block.getType(), held.getType(), true);
            return Decision.INSTANT;
        }

        final double basePerTick =
                (double) props.getBreakSpeed() / (ToolMiningSpeed.VANILLA_TICK_DIVISOR * hardness);
        final boolean instant = basePerTick * playerStateMultiplier(player) >= 1.0;
        if (!smart) record(block.getType(), held.getType(), instant);
        return instant ? Decision.INSTANT : Decision.NOT_INSTANT;
    }

    /**
     * Cheap netty-thread estimate of "would this break instantly right now?",
     * mirroring the resolver's <i>vanilla-fallback</i> path
     * ({@code DefaultBlockBreakResolver#vanillaFallbackSpeed} folded into the
     * tick progress formula) using only off-thread chunk reads — the same
     * accepted Paper risk as {@link ClientBlockSync#ackAndResync}. It deliberately
     * cannot see custom {@code ToolComponent}s, per-player global rules or
     * smart-block overrides (all main-thread-only), so it only ever guesses for
     * plain vanilla-speed breaks; everything else falls through to the cache/tick
     * path on first hit and is predicted thereafter. Every guess is re-validated
     * by {@link #resolve} on the main thread before the break commits, which
     * restores + falls back on a miss and seeds the verdict cache.
     *
     * <p>Caller wraps this in a {@code try/catch} (off-thread reads can race a
     * concurrent write); it does not catch internally.
     */
    boolean estimatesInstantVanilla(Player player, Block block, Material blockType, ItemStack held) {
        if (CARRIER_MATERIALS.contains(blockType)) return false;

        final float hardness = blockType.getHardness();
        if (hardness < 0f) return false; // unbreakable (bedrock, etc.)
        if (hardness == 0f) return true; // grass/flowers/fire — always instant

        float speed = block.getDestroySpeed(held); // vanilla tool speed vs this block
        if (!block.isPreferredTool(held)) {
            speed /= (100f / 30f); // vanilla "wrong tool for drops" speed penalty
        }
        final int scaled = Math.max(BlockBreakProperties.MIN_SPEED,
                Math.round(speed * ToolMiningSpeed.SCALE));
        final double progressPerTick = scaled
                / (ToolMiningSpeed.VANILLA_TICK_DIVISOR * hardness)
                * playerStateMultiplier(player);
        return progressPerTick >= 1.0;
    }

    /**
     * Combined multiplier for the four vanilla player-state modifiers (Minecraft Wiki "Breaking").
     * <ul>
     *   <li>Haste: ×(1 + 0.2 × level)</li>
     *   <li>Mining Fatigue: ×0.3<sup>min(level, 4)</sup></li>
     *   <li>Head submerged in water without Aqua Affinity: ×0.2</li>
     *   <li>Feet not on ground: ×0.2</li>
     * </ul>
     * Bukkit potion amplifiers are 0-indexed (Haste I → amplifier 0), so we add 1 to get level.
     */
    static double playerStateMultiplier(Player player) {
        double multiplier = 1.0;

        final PotionEffect haste = player.getPotionEffect(PotionEffectType.HASTE);
        if (haste != null) {
            multiplier *= 1.0 + 0.2 * (haste.getAmplifier() + 1);
        }

        final PotionEffect fatigue = player.getPotionEffect(PotionEffectType.MINING_FATIGUE);
        if (fatigue != null) {
            final int level = Math.min(fatigue.getAmplifier() + 1, 4);
            multiplier *= Math.pow(0.3, level);
        }

        if (isHeadInWater(player) && !hasAquaAffinity(player)) {
            multiplier *= 0.2;
        }

        if (!player.isOnGround()) {
            multiplier *= 0.2;
        }

        return multiplier;
    }

    private static boolean isHeadInWater(Player player) {
        final Location eyes = player.getEyeLocation();
        final Material eyeBlock = eyes.getBlock().getType();
        return eyeBlock == Material.WATER || eyeBlock == Material.BUBBLE_COLUMN;
    }

    /**
     * Wiki "Breaking → Instant breaking": creative mode breaks any block instantly except when
     * holding swords, tridents, maces, or debug sticks (Java Edition). Spears don't exist in
     * vanilla Java.
     */
    static boolean isCreativeInstant(Player player, ItemStack held) {
        if (player.getGameMode() != GameMode.CREATIVE) return false;
        if (held == null) return true;
        final Material type = held.getType();
        if (Tag.ITEMS_SWORDS.isTagged(type)) return false;
        return type != Material.TRIDENT && type != Material.MACE && type != Material.DEBUG_STICK;
    }

    private static boolean hasAquaAffinity(Player player) {
        final ItemStack helmet = player.getInventory().getHelmet();
        return helmet != null && helmet.containsEnchantment(Enchantment.AQUA_AFFINITY);
    }
}
