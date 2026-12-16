package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.BlockTossObject;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Block Toss, a charge on right click with a sword: the click raises a boulder of the blocks under the mage beside
 * them, which grows while they keep their hand raised with the sword. On letting go it is thrown, faster and harder
 * the more it was charged, and bursts on the first enemy or block it meets, hurting and knocking back the enemies
 * around it that can see it.
 * <p>
 * The listener kept the charge and the boulders in maps, ticked by two updaters, and heard the boulder's arrow land in
 * a {@code ProjectileHitEvent} handler. Here one running execution holds the charge ({@link #CHARGE}, which the charge
 * bar reads) and then waits until its boulders have burst, which is when the delayed cooldown starts, as
 * {@code isUsingSkill} made it; each boulder is one of the mage's {@link SkillProjectiles}, which also crumbles it
 * when the mage dies, quits or drops the skill. The arrow's landing is a background interaction on projectile hit.
 * A charge {@link ChannelInterrupts} breaks off crumbles its boulder unthrown, where the listener left it beside the
 * mage.
 * <p>
 * <b>Shared projectile path.</b> The throw is a {@link ProjectileVolley} with the use's change to its modifiers, kept
 * from the click ({@link #fire}): the charged boulder goes in the centre and Multishot throws more beside it, which
 * hurt each enemy once between them; Chain jumps on from the first enemy a burst hurts. A burst already reaches every
 * enemy in its radius, so Pierce adds nothing ({@link #piercesEveryTarget}). The damage and radius go through the stat
 * lookup.
 */
@Singleton
public class BlockTossInteraction extends ProjectileSkillInteraction<BlockToss, BlockTossObject> {

    /** The use's change to its modifiers, kept from the click to the throw. */
    static final ChainKey<UnaryOperator<ProjectileModifiers>> CHANGE = ChainKey.of("block_toss.change");

    /** The boulder that charges beside the mage. */
    static final ChainKey<Boulder> CHARGING = ChainKey.of("block_toss.charging");

    /** The boulders thrown, once let go. */
    static final ChainKey<List<Boulder>> THROWN = ChainKey.of("block_toss.thrown");

    /** How long a thrown boulder can fly before it crumbles. */
    static final long BOULDER_LIFETIME = 10_000L;

    private final ChannelInterrupts interrupts;
    private final DamageEventProcessor damageEventProcessor;
    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<BlockToss>> background;

    @Inject
    BlockTossInteraction(BlockToss skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                         DamageEventProcessor damageEventProcessor, SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.interrupts = interrupts;
        this.damageEventProcessor = damageEventProcessor;
        this.projectiles = projectiles;
        this.background = List.of(new Landed());
    }

    @Override
    public @NotNull List<SkillInteraction<BlockToss>> getBackground() {
        return background;
    }

    /**
     * Raises the boulder and starts charging; the boulders are thrown with {@code change} on letting go.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        final Boulder boulder = boulder(player);
        boulder.object.spawn(skill.getSize());
        context.set(CHANGE, change);
        context.set(CHARGING, boulder);
        context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE, skill.getChargePerSecond(level))));
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final List<Boulder> thrown = context.getOrNull(THROWN);
        if (thrown != null) {
            return thrown.stream().anyMatch(Boulder::inFlight)
                    ? new InteractionResult.Running(Long.MAX_VALUE) : InteractionResult.Success.ADVANCE;
        }

        final ChargeData charge = context.getOrNull(CHARGE);
        final Boulder boulder = context.getOrNull(CHARGING);
        if (charge == null || boulder == null || interrupts.interrupted(player, skill)) {
            return InteractionResult.Success.ADVANCE; // interrupted: crumbled unthrown in end
        }

        if (skill.isHolding(player) && player.isHandRaised()) {
            charge.tick();
            charge.tickSound(player);
            if (charge.getCharge() < 1) {
                boulder.object.setSize(boulder.object.getSize() + skill.getSize(level) / 20);
            }
            return new InteractionResult.Running(Long.MAX_VALUE);
        }

        context.remove(CHARGE);
        context.remove(CHARGING);
        final List<Boulder> boulders = release(player, level, boulder, charge.getCharge(),
                context.getOrDefault(CHANGE, UnaryOperator.identity()));
        context.set(THROWN, boulders);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        context.remove(CHARGE);
        final Boulder unthrown = context.getOrNull(CHARGING);
        if (unthrown != null) {
            context.remove(CHARGING);
            unthrown.discard();
        }
    }

    /**
     * Throws the charged boulder where the mage looks and, with Multishot, fresh ones beside it.
     *
     * @return the boulders thrown, centre first
     */
    List<Boulder> release(Player player, int level, Boulder charged, float charge,
                          UnaryOperator<ProjectileModifiers> change) {
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
        final List<Boulder> thrown = new ArrayList<>();
        ProjectileVolley.fire((caster, lvl, direction, mods) -> {
            final Boulder boulder;
            if (thrown.isEmpty()) {
                boulder = charged;
            } else {
                boulder = boulder(caster);
                boulder.object.spawn(charged.object.getSize());
            }
            throwBoulder(caster, lvl, boulder, direction, mods, charge);
            thrown.add(boulder);
            return boulder.object;
        }, player, level, aim(player), modifiers);
        return thrown;
    }

    /**
     * One boulder thrown at no charge. A use throws its boulders on letting go, at the charge reached
     * ({@link #release}).
     */
    @Override
    public @Nullable BlockTossObject launch(@NotNull Player player, int level, @NotNull Vector direction,
                                            @NotNull ProjectileModifiers modifiers) {
        final Boulder boulder = boulder(player);
        boulder.object.spawn(skill.getSize());
        throwBoulder(player, level, boulder, direction, modifiers, 0f);
        return boulder.object;
    }

    /**
     * A burst already reaches every enemy in its radius.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    private void throwBoulder(Player player, int level, Boulder boulder, Vector direction,
                              ProjectileModifiers modifiers, float charge) {
        boulder.modifiers = modifiers;
        boulder.object.setHits(modifiers.hitSet());
        final double damage = modifiers.damage(skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level))) * charge;
        boulder.object.throwBoulder(skill.getSpeed(level) * charge,
                skill.stat(player, SkillStat.RADIUS, skill.getRadius(level)), damage, direction);
    }

    /** A new boulder of the blocks under the mage, tracked from now on. */
    private Boulder boulder(Player player) {
        final Location feet = player.getLocation();
        final double radius = skill.getBaseRadius();
        // Clone the blocks under the player to add realism
        final List<BlockData> clonedBlocks = new ArrayList<>();
        for (double x = -radius; x < radius; x++) {
            for (double z = -radius; z < radius; z++) {
                final Block block = feet.clone().add(x, -1.0, z).getBlock();
                if (BlockKinds.solid(block)) {
                    clonedBlocks.add(block.getBlockData());
                }
            }
        }
        if (clonedBlocks.isEmpty()) {
            clonedBlocks.add(Bukkit.createBlockData(Material.DIRT));
            clonedBlocks.add(Bukkit.createBlockData(Material.COBBLESTONE));
            clonedBlocks.add(Bukkit.createBlockData(Material.STONE));
        }
        final Boulder boulder = new Boulder(player,
                new BlockTossObject(clonedBlocks, skill, player, damageEventProcessor));
        projectiles.track(player, skill, boulder);
        return boulder;
    }

    /** The boulder bursts, and Chain jumps on from the first enemy it hurt. */
    void impact(@NotNull Boulder boulder) {
        final List<LivingEntity> hurt = boulder.object.impact(boulder.caster);
        final ProjectileModifiers modifiers = boulder.modifiers;
        if (hurt.isEmpty() || modifiers == null || modifiers.chains() <= 0) {
            return;
        }
        final Set<UUID> hits = new HashSet<>();
        hurt.forEach(entity -> hits.add(entity.getUniqueId()));
        ProjectileChain.jump(boulder.caster, hurt.getFirst(), boulder.object.getDamage(), modifiers, hits,
                (next, damage) -> damageEventProcessor.processDamageEvent(new DamageEvent(next, boulder.caster, null,
                        new SkillDamageCause(skill).withBukkitCause(PROJECTILE), damage, skill.getName())));
    }

    /**
     * One boulder of the mage's: beside them while it charges, then thrown. {@link SkillProjectiles} ticks it, which
     * moves it with the mage, checks what the thrown boulder touches, and crumbles it when it is done.
     */
    final class Boulder implements SkillProjectile {

        private final Player caster;
        private final BlockTossObject object;
        private @Nullable ProjectileModifiers modifiers;
        private boolean discarded;

        private Boulder(Player caster, BlockTossObject object) {
            this.caster = caster;
            this.object = object;
        }

        /** @return whether the boulder is still on its way: charging, or thrown and not yet burst */
        boolean inFlight() {
            return !discarded && (!object.isThrown() || (!object.isImpacted()
                    && !UtilTime.elapsed(object.getCastTime(), BOULDER_LIFETIME)));
        }

        @Override
        public void tick() {
            if (object.isThrown() && !object.isImpacted()) {
                final Arrow reference = object.getReferenceEntity();
                final double hitBox = skill.getHitBoxSize();
                final List<Entity> nearby = reference.getNearbyEntities(hitBox, hitBox, hitBox);
                nearby.remove(caster);
                nearby.removeIf(entity -> !(entity instanceof LivingEntity)
                        || entity instanceof ArmorStand
                        || (entity instanceof HumanEntity human && human.getGameMode() == GameMode.SPECTATOR));
                if (!nearby.isEmpty() || !reference.getLocation().getBlock().isPassable()) {
                    impact(this);
                }
            }
            object.tick();
        }

        @Override
        public boolean isFinished() {
            return discarded
                    || (object.isThrown() && UtilTime.elapsed(object.getCastTime(), BOULDER_LIFETIME))
                    || (object.isImpacted() && object.getImpactTicks() > 30);
        }

        @Override
        public void finish() {
            discard();
        }

        @Override
        public void discard() {
            discarded = true;
            object.despawn();
        }
    }

    /** One of the mage's boulder arrows landed: it bursts there, and the arrow is gone. */
    private final class Landed extends SkillInteraction<BlockToss> {

        private Landed() {
            super(BlockTossInteraction.this.skill, InteractionInputs.PROJECTILE_HIT,
                    BlockTossInteraction.this.levels, BlockTossInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final Projectile hit = context.getOrNull(InputMeta.PROJECTILE);
            if (!(hit instanceof Arrow arrow)) {
                return InteractionResult.Success.ADVANCE;
            }
            for (Boulder boulder : projectiles.<Boulder>of(player, skill)) {
                if (arrow.equals(boulder.object.getReferenceEntity())) {
                    impact(boulder);
                    final ProjectileHitEvent event = context.getOrNull(InputMeta.PROJECTILE_HIT_EVENT);
                    if (event != null) {
                        event.setCancelled(true);
                    }
                    arrow.remove();
                    break;
                }
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
