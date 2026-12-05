package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.location.Facing;
import me.mykindos.betterpvp.core.utilities.location.Surfaces;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * Arctic Armour, toggled by dropping a weapon. While it is on, every tick costs energy and gives the mage and the
 * allies in the radius resistance; every tenth of a second snow swirls around the mage and still water near them
 * freezes for a while; and the mage's melee hits slow. The hit is a background interaction on damage dealt at
 * {@code NORMAL}, where its listener ran. The radius and freeze time go through the stat lookup.
 */
@Singleton
public class ArcticArmourInteraction extends MageToggleInteraction<ArcticArmour> {

    private final WorldBlockHandler blockHandler;
    private final ToggleDrops drops;

    @Inject
    ArcticArmourInteraction(ArcticArmour skill, SkillLevelService levels, SkillCosts costs, EnergyService energy,
                            EffectManager effects, ToggleDrops drops, WorldBlockHandler blockHandler) {
        super(skill, levels, costs, energy, effects, drops);
        this.blockHandler = blockHandler;
        this.drops = drops;
        addBackground(new Chill());
    }

    /**
     * For an override that keeps the armour and changes its slow ({@link PermafrostInteraction}).
     */
    protected ArcticArmourInteraction(@NotNull ArcticArmourInteraction base) {
        this(base.skill, base.levels, base.costs, base.energy, base.effects, base.drops, base.blockHandler);
    }

    /** @return the level of Slowness the mage's hits give */
    protected int slownessStrength() {
        return skill.getSlownessStrength();
    }

    private int radius(Player player, int level) {
        return (int) skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
    }

    @Override
    protected boolean process(@NotNull Player player, int level) {
        if (skill.due(player, "audio", 1000)) {
            player.getWorld().playSound(player.getLocation(), Sound.WEATHER_RAIN, 0.3F, 0.0F);
        }
        if (skill.due(player, "snowAura", 100)) {
            snowAura(player, level);
        }

        if (!energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            return false;
        }

        final List<KeyValue<Player, EntityProperty>> nearby = UtilPlayer.getNearbyPlayers(player, radius(player, level));
        nearby.add(new KeyValue<>(player, EntityProperty.FRIENDLY));
        for (KeyValue<Player, EntityProperty> nearbyEnt : nearby) {
            if (nearbyEnt.getValue() == EntityProperty.FRIENDLY) {
                effects.addEffect(nearbyEnt.getKey(), EffectTypes.RESISTANCE, skill.getResistanceStrength(), 1000);
            }
        }
        return true;
    }

    private void snowAura(Player player, int level) {
        final int distance = radius(player, level);
        // Spin particles around the player in the radius
        final int angle = (int) ((System.currentTimeMillis() / 10) % 360);
        playEffects(player, distance, -angle);
        playEffects(player, distance, angle);
        playEffects(player, distance, -angle + 180f);
        playEffects(player, distance, angle + 180f);

        convertWaterToIce(player, skill.stat(player, SkillStat.DURATION, skill.getDuration(level)), distance);
    }

    private void playEffects(final Player player, float radius, float angle) {
        final Location reference = player.getLocation();
        reference.setPitch(0);

        final Location relative = Facing.fromAngleDistance(reference, radius, angle);
        final Optional<Location> closestSurface = Surfaces.getClosestSurfaceBlock(relative, 3, true);
        closestSurface.ifPresent(loc -> loc.add(0, 2.2, 0));
        final Location result = closestSurface.orElse(relative.add(0, 1.2, 0));
        Particle.CLOUD.builder().speed(0).location(result).receivers(60).spawn();
    }

    private void convertWaterToIce(Player player, double duration, int radius) {
        // Sort by height descending
        final HashMap<Block, Double> inRadius = BlockShapes.getInRadius(player.getLocation(), radius);
        final Collection<Block> blocks = inRadius.keySet().stream()
                .sorted((b1, b2) -> b2.getLocation().getBlockY() - b1.getLocation().getBlockY())
                .toList();

        for (Block block : blocks) {
            if (block.getLocation().getY() > player.getLocation().getY()) {
                continue;
            }

            final boolean water = BlockKinds.isWater(block);
            if (!water && block.getType() != Material.ICE) {
                continue;
            }

            final Block top = block.getRelative(0, 1, 0);
            if (BlockKinds.isWater(top)) {
                continue;
            }

            if (blockHandler.isRestoreBlock(block, "Ice Prison") && !block.getWorld().getName().equalsIgnoreCase(BPvPWorld.MAIN_WORLD_NAME)) {
                continue;
            }

            if (block.getBlockData() instanceof Levelled levelled && levelled.getLevel() > 0) {
                continue;
            }

            final long expiryOffset = (long) (100 * (inRadius.get(block) * radius));
            final long delay = (long) Math.pow((1 - inRadius.get(block)) * radius, 2);
            blockHandler.scheduleRestoreBlock(player, block, Material.ICE, delay, ((long) duration * 1000) + expiryOffset, false);

            if (Math.random() < 0.025) {
                Particle.SNOWFLAKE.builder().speed(0).location(block.getLocation()).receivers(60).spawn();
            }
        }
    }

    /** A melee hit while the armour is on slows the target. */
    void chill(Player player, DamageEvent event) {
        if (event.isCancelled() || !event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!skill.isActive(player)) return;
        effects.addEffect(event.getLivingDamagee(), player, EffectTypes.SLOWNESS, slownessStrength(), 1000);
    }

    /** The mage's melee hits while the armour is on. */
    private final class Chill extends SkillInteraction<ArcticArmour> {

        private Chill() {
            super(ArcticArmourInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    ArcticArmourInteraction.this.levels, ArcticArmourInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                chill(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
