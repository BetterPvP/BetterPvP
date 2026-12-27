package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissureBlock;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissureCast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissurePath;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fissure, on right click with an axe while on the ground: the path ahead cracks open at once, slowing and stopping
 * the jumps of whoever stands on it, then rises one block a tick, hurting each enemy it reaches by how far it has run.
 * <p>
 * The listener skill's {@code canUse} only refused a mage in the air, with a message, so that is {@link #beforeCosts}.
 * Each cast rises on a task of its own instead of a list the skill ticked in an updater. The slow and the damage go
 * through the stat lookup.
 */
@Singleton
public class FissureInteraction extends SkillInteraction<Fissure> {

    private final Champions champions;
    private final EffectManager effects;
    private final WorldBlockHandler blockHandler;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    FissureInteraction(Fissure skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                       EffectManager effects, WorldBlockHandler blockHandler,
                       DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.blockHandler = blockHandler;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (Footing.isGrounded(player)) {
            return null;
        }
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.mage.fissure.grounded",
                skill.getDisplayName().color(NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final FissureCast cast = cast(player, level);
        // The path hits on later ticks, which read the damage as the cast does (an echo's included)
        final CastScope.Captured scope = CastScope.capture();
        new BukkitRunnable() {
            @Override
            public void run() {
                scope.run(cast::process);
                if (cast.isFinished()) {
                    cancel();
                }
            }
        }.runTaskTimer(champions, 1, 1);
        return InteractionResult.Success.ADVANCE;
    }

    /** Lays out the cast's path, cracking it open and slowing whoever stands on it. */
    @NotNull FissureCast cast(@NotNull Player player, int level) {
        final FissureCast cast = new FissureCast(skill, player, level, skill.getFissureDistance(level), this::raise);
        final FissurePath path = new FissurePath();
        path.createPath(cast);
        cast.setFissurePath(path);

        final long slow = (long) (skill.stat(player, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000);
        for (FissureBlock fissureBlock : path.getFissureBlocks()) {
            final Block block = fissureBlock.getBlock();
            player.getWorld().playEffect(block.getLocation(), Effect.DESTROY_BLOCK, block.getBlockData());
            player.getWorld().playEffect(block.getLocation().add(0, 1, 0), Effect.DESTROY_BLOCK, block.getBlockData());
            for (LivingEntity entity : fissureBlock.getNearbyEntities()) {
                if (entity.getLocation().getBlockY() == block.getY() + 1 || entity.getLocation().getBlock().equals(block)) {
                    effects.addEffect(entity, player, EffectTypes.SLOWNESS, skill.getSlownessLevel(), slow);
                    effects.addEffect(entity, player, EffectTypes.NO_JUMP, slow);
                }
            }
        }
        return cast;
    }

    /** Raises one block of the path, if it is free, and hits whoever is next to it. */
    private void raise(FissureCast cast, FissureBlock fissureBlock) {
        final Block targetBlock = fissureBlock.getBlock();
        if (!BlockKinds.airFoliage(targetBlock)) {
            return;
        }
        final Material materialToSet = fissureBlock.getMaterialToSet();
        blockHandler.addRestoreBlock(cast.getPlayer(), targetBlock, fissureBlock.getBlockData(), materialToSet,
                (long) (skill.getFissureExpireDuration() * 1000), true, "Fissure");
        targetBlock.getWorld().playEffect(targetBlock.getLocation(), Effect.DESTROY_BLOCK, materialToSet.createBlockData());

        final Location startLocation = cast.getFissurePath().getStartLocation();
        final Location blockLocation = fissureBlock.getBlock().getLocation();
        hit(cast, fissureBlock, (int) UtilMath.offset2d(startLocation, blockLocation));
    }

    private void hit(FissureCast cast, FissureBlock fissureBlock, int distance) {
        final Player caster = cast.getPlayer();
        for (LivingEntity livingEntity : fissureBlock.getNearbyEntities()) {
            if (!cast.getEntitiesHit().add(livingEntity.getUniqueId())) {
                continue;
            }
            final double damage = skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(distance, cast.getLevel()));
            damageEventProcessor.processDamageEvent(new DamageEvent(livingEntity, caster, null,
                    new SkillDamageCause(skill), damage, "Fissure"));
            UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                    Translations.keyOrText(livingEntity.getName()).color(NamedTextColor.YELLOW),
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            UtilMessage.message(livingEntity, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                    Component.text(caster.getName(), NamedTextColor.YELLOW),
                    skill.getDisplayName().color(NamedTextColor.GREEN));
        }
    }
}
