package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BoneSpike;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.location.Surfaces;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gravebind, on dropping a weapon: bone dust telegraphs the radius, then spikes erupt and root every grounded enemy
 * still inside it. It was a toggle skill used through {@code PlayerUseToggleSkillEvent}; it now fires the same use
 * event as every active skill on interactions, so its gates, costs and "used" message are unchanged.
 */
@Singleton
public class GravebindInteraction extends SkillInteraction<Gravebind> {

    private final Champions champions;
    private final EffectManager effects;

    @Inject
    GravebindInteraction(Gravebind skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                         EffectManager effects, ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.champions = champions;
        this.effects = effects;
        addStartCondition(drops.weaponDropped());
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location origin = player.getLocation().clone();
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        final double duration = skill.stat(player, SkillStat.DURATION, skill.getDuration(level));
        final int telegraphTicks = Math.max(1, (int) Math.round(skill.getTelegraphDuration() * 20));
        new SoundEffect(Sound.ENTITY_SKELETON_AMBIENT, 0.6f, 1.4f).play(origin);

        new BukkitRunnable() {

            private final List<BoneSpike> spikes = new ArrayList<>();
            private int ticks;

            @Override
            public void run() {
                if (ticks < telegraphTicks) {
                    telegraph(origin, radius);
                } else if (ticks == telegraphTicks) {
                    erupt(player, origin, level, radius, duration, spikes);
                } else {
                    spikes.forEach(BoneSpike::tick);
                    if (spikes.stream().allMatch(BoneSpike::isFinished)) {
                        cancel();
                    }
                }

                ticks++;
            }
        }.runTaskTimer(champions, 0L, 1L);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Surfacing bone dust that tells everyone standing in the radius exactly where the spikes are about to come up,
     * and gives them the window to jump clear.
     */
    private void telegraph(Location origin, double radius) {
        for (int i = 0; i < 6; i++) {
            groundPointNear(origin, radius).ifPresent(point -> Particle.BLOCK.builder()
                    .location(point)
                    .data(Material.BONE_BLOCK.createBlockData())
                    .offset(0.25, 0, 0.25)
                    .count(4)
                    .speed(0)
                    .allPlayers()
                    .spawn());
        }
    }

    /** Roots every grounded enemy in the radius and returns how many were caught. */
    int erupt(Player player, Location origin, int level, double radius, double duration, List<BoneSpike> spikes) {
        final long durationMillis = (long) (duration * 1000);
        final int lingerTicks = (int) Math.round(duration * 20);

        new SoundEffect(Sound.BLOCK_BONE_BLOCK_BREAK, 0.5f, 1.5f).play(origin);
        new SoundEffect(Sound.ENTITY_SKELETON_HURT, 0.7f, 1.2f).play(origin);

        for (int i = 0; i < skill.getFieldSpikes(); i++) {
            groundPointNear(origin, radius).ifPresent(point -> spikes.add(new BoneSpike(point, lingerTicks)));
        }

        int caught = 0;
        for (Player enemy : UtilPlayer.getNearbyEnemies(player, origin, radius)) {
            if (!Footing.isGrounded(enemy)) continue;
            caught++;

            effects.addEffect(enemy, player, EffectTypes.ROOTED, skill.getName(), level, durationMillis);

            // A denser thicket around whoever got caught, so being held is obvious to both sides
            for (int i = 0; i < skill.getCaughtSpikes(); i++) {
                groundPointNear(enemy.getLocation(), skill.getCaughtSpikeRadius()).ifPresent(point -> spikes.add(new BoneSpike(point, lingerTicks)));
            }

            UtilMessage.message(enemy, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                    Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                    Translations.keyOrText(enemy.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        }
        return caught;
    }

    /**
     * @return a surface location uniformly scattered across the disc around {@code center}, or empty if there is no
     * reachable ground there
     */
    private Optional<Location> groundPointNear(Location center, double radius) {
        final double angle = UtilMath.RANDOM.nextDouble() * Math.PI * 2;
        final double distance = Math.sqrt(UtilMath.RANDOM.nextDouble()) * radius;
        final Location offset = center.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        return Surfaces.getClosestSurfaceBlock(offset, 3.0, true).map(location -> location.add(0, 1.1, 0));
    }
}
