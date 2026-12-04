package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.world.blocks.RestoreBlock;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * Ice Prison, on right click with an axe: throw an orb of ice that builds a sphere of ice where it hits someone or the
 * ground. The ice melts after the duration, the lower blocks a little later than the upper. Sneaking and using it
 * again while a prison stands breaks it at once, for free.
 * <p>
 * The orb goes through the shared projectile path (CLANS-218), so Multishot throws several. It hurts no one, so Pierce
 * and Chain have nothing to act on ({@link #piercesEveryTarget}). Core's throwables still fly it; each orb carries its
 * own level. The listener skill hid the sneak-to-break in {@code canUse}, which ran after every gate and before the
 * cooldown and refused the use; that is {@link #beforeCosts}, the same step. The radius and duration go through the
 * stat lookup.
 * <p>
 * <b>Why this is still a listener.</b> A prison shatters when its mage dies. Core has no input for the dying player's
 * own death (the actor's state is simply dropped), so that one handler stays.
 */
@Singleton
public class IcePrisonInteraction extends ProjectileSkillInteraction<IcePrison, ThrowableItem> implements Listener {

    private final WorldBlockHandler blockHandler;
    private final ThrowableHandler throwables;
    private final CooldownManager cooldowns;

    @Inject
    IcePrisonInteraction(IcePrison skill, SkillLevelService levels, SkillCosts costs, WorldBlockHandler blockHandler,
                         ThrowableHandler throwables, CooldownManager cooldowns) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.blockHandler = blockHandler;
        this.throwables = throwables;
        this.cooldowns = cooldowns;
    }

    /**
     * For an override that throws the same orb and builds something else where it lands ({@link GlacialWallInteraction}).
     */
    protected IcePrisonInteraction(@NotNull IcePrisonInteraction base) {
        this(base.skill, base.levels, base.costs, base.blockHandler, base.throwables, base.cooldowns);
    }

    /**
     * Sneaking with a prison standing breaks it instead of throwing, which costs nothing.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (!player.isSneaking() || !hasActivePrison(player)) {
            return null;
        }
        if (cooldowns.use(player, skill.getName() + "Despawn", 0.2, false)) {
            despawn(player);
        }
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    public @Nullable ThrowableItem launch(@NotNull Player player, int level, @NotNull Vector direction,
                                          @NotNull ProjectileModifiers modifiers) {
        final Item item = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.ICE));
        item.setVelocity(direction.clone().multiply(skill.getSpeed()));
        final ThrowableItem throwableItem = new ThrowableItem(new Orb(level), item, player, skill.getName(), 10000, true);
        throwableItem.setCollideGround(true);
        throwableItem.setCanHitFriendlies(true);
        throwables.addThrowable(throwableItem);
        throwableItem.getLastLocation().getWorld().playSound(throwableItem.getLastLocation(), Sound.ENTITY_SILVERFISH_HURT, 2f, 1f);
        return throwableItem;
    }

    /**
     * The orb hurts no one, so there is nothing for a pierce to pass through.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    /**
     * What the orb builds where it lands: a sphere of ice, its lower blocks lasting a little longer.
     *
     * @param thrower who threw it
     * @param level   the level it was thrown at
     * @param center  where it landed
     */
    protected void freeze(@NotNull Player thrower, int level, @NotNull Location center) {
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_STEP, 1f, 1f);
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);

        final int size = (int) skill.stat(thrower, SkillStat.RADIUS, skill.getSphereSize());
        final double duration = skill.stat(thrower, SkillStat.DURATION, skill.getDuration(level));
        for (Location loc : UtilMath.sphere(center, size, true)) {
            final double offset = ((double) (center.getBlockY() - loc.getBlockY()) / size) * skill.getVariance();
            placeIce(thrower, loc, duration + offset);
        }
    }

    /**
     * Turns one free block (air or foliage, never redstone) into ice for {@code seconds}, as part of the thrower's
     * prison so it can be broken early.
     *
     * @return whether the block became ice
     */
    protected boolean placeIce(@NotNull Player thrower, @NotNull Location loc, double seconds) {
        if (BlockKinds.isRedstone(loc.getBlock())) {
            return false;
        }
        if (loc.getBlock().getType() != Material.AIR && !BlockKinds.airFoliage(loc.getBlock())) {
            return false;
        }
        if (blockHandler.addRestoreBlock(thrower, loc.getBlock(), Material.ICE, (long) (seconds * 1000), true,
                skill.getName()) == null) {
            return false;
        }
        loc.getBlock().setType(Material.ICE);
        loc.getWorld().playSound(loc, Sound.BLOCK_GLASS_STEP, 1f, 1f);
        loc.getWorld().playSound(loc, Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
        return true;
    }

    boolean hasActivePrison(@NotNull Player player) {
        return !blockHandler.getRestoreBlocks(player, skill.getName()).isEmpty();
    }

    /** Breaks the player's prison at once. */
    void despawn(@NotNull Player player) {
        final List<RestoreBlock> blocks = blockHandler.getRestoreBlocks(player, skill.getName());
        if (blocks.isEmpty()) {
            return;
        }
        final Collection<Player> receivers = player.getWorld().getNearbyPlayers(blocks.getFirst().getBlock().getLocation(), 60);
        for (RestoreBlock block : blocks) {
            final Location loc = block.getBlock().getLocation();
            loc.getWorld().playSound(loc, Sound.BLOCK_GLASS_STEP, 0.4f, 1.8f);
            loc.getWorld().playSound(loc, Sound.BLOCK_GLASS_BREAK, 0.3f, 1.9f);
            Particle.CLOUD.builder().location(loc).receivers(receivers).speed(0).spawn();
            block.restore();
        }
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.mage.ice-prison.destroyed",
                skill.getDisplayName().color(NamedTextColor.GREEN));
    }

    /** A prison shatters when its mage dies. */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        final Player player = event.getEntity();
        final List<RestoreBlock> blocks = blockHandler.getRestoreBlocks(player, skill.getName());
        if (blocks.isEmpty()) {
            return;
        }

        final Collection<Player> receivers = player.getWorld().getNearbyPlayers(blocks.getFirst().getBlock().getLocation(), 60);
        for (RestoreBlock block : blocks) {
            final Location loc = block.getBlock().getLocation();
            loc.getWorld().playSound(loc, Sound.BLOCK_GLASS_BREAK, 0.6f, 0.8f);
            Particle.CLOUD.builder().location(loc).receivers(receivers).speed(0).spawn();
            block.restore();
        }
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.mage.ice-prison.shattered",
                skill.getDisplayName().color(NamedTextColor.GREEN));
    }

    /** One orb in flight, carrying the level it was thrown at. */
    private final class Orb implements ThrowableListener {

        private final int level;

        private Orb(int level) {
            this.level = level;
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            landed(throwableItem);
        }

        @Override
        public void onThrowableHitGround(ThrowableItem throwableItem, LivingEntity thrower, Location location) {
            landed(throwableItem);
        }

        private void landed(ThrowableItem throwableItem) {
            if (throwableItem.getThrower() instanceof Player player) {
                freeze(player, level, throwableItem.getItem().getLocation());
            }
        }

        @Override
        public void onTick(ThrowableItem throwableItem) {
            final Location last = throwableItem.getLastLocation();
            last.getWorld().playSound(last, Sound.BLOCK_LAVA_EXTINGUISH, 0.6f, 1.6f);
            last.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, last, 1);
        }
    }
}
