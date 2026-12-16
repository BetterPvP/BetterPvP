package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import org.bukkit.Effect;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.type.Ladder;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wither;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * Rooting Axe: an axe hit, off cooldown, sinks a grounded enemy a block into solid ground and stops them jumping.
 * Runs on damage dealt at {@code NORMAL}, where its listener ran; the cooldown starts only when someone is rooted, as
 * before. The duration goes through the stat lookup.
 */
@Singleton
public class RootingAxeInteraction extends SkillInteraction<RootingAxe> {

    private final EffectManager effects;
    private final CooldownManager cooldowns;
    private final WorldBlockHandler blockHandler;

    @Inject
    RootingAxeInteraction(RootingAxe skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                          CooldownManager cooldowns, WorldBlockHandler blockHandler) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.effects = effects;
        this.cooldowns = cooldowns;
        this.blockHandler = blockHandler;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            root(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void root(Player damager, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!SkillWeapons.isHolding(damager, SkillType.AXE)) return;
        if (event.getDamagee() instanceof Wither) return;
        if (!event.isDamageeLiving()) return;
        if (!Footing.isGrounded(event.getDamagee())) return;
        final LivingEntity damagee = event.getLivingDamagee();
        if (effects.hasEffect(damagee, EffectTypes.PROTECTION)) return;
        if (damagee instanceof Player && effects.hasEffect(damager, EffectTypes.PROTECTION)) return;

        final Block block = damagee.getLocation().getBlock().getRelative(0, -1, 0);
        final BlockData blockData = block.getBlockData();
        if (blockData instanceof Slab || blockData instanceof Openable || blockData instanceof Ladder) {
            return;
        }

        final Block blockMoreUnder = damagee.getLocation().getBlock().getRelative(0, -2, 0);
        if (!isRootable(blockMoreUnder)) {
            return;
        }

        final Block blockUnder = damagee.getEyeLocation().getBlock().getRelative(0, -1, 0);
        if (BlockKinds.airFoliage(blockUnder) && !BlockKinds.airFoliage(blockMoreUnder)
                && !BlockKinds.airFoliage(block) && !block.isLiquid() && !blockMoreUnder.isLiquid()
                && cooldowns.use(damager, skill.getName(), skill.getCooldown(damager, level), false)) {
            damagee.teleport(damagee.getLocation().add(0, -1, 0));
            damagee.getWorld().playEffect(damagee.getLocation(), Effect.DESTROY_BLOCK, damagee.getLocation().getBlock().getBlockData());
            effects.addEffect(damagee, damager, EffectTypes.NO_JUMP,
                    (long) (skill.stat(damager, SkillStat.DURATION, skill.getDuration(level)) * 1000));
        }
    }

    private boolean isRootable(Block block) {
        final BoundingBox boundingBox = block.getBoundingBox();
        return BlockKinds.solid(block) && boundingBox.getHeight() == 1.0 && boundingBox.getWidthX() == 1.0
                && boundingBox.getWidthZ() == 1.0 && !blockHandler.isRestoreBlock(block);
    }
}
