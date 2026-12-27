package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Blood Compass, on dropping a weapon: blood lines are drawn to the nearest enemies, and each one a line reaches
 * glows for the warlock and nearby allies. It was a toggle skill used through {@code PlayerUseToggleSkillEvent}; it now
 * fires the same use event as every active skill on interactions, so its gates, costs and "used" message are
 * unchanged. A new use replaces a draw still in progress, as before; the running draw is kept under {@link #DRAWING}.
 */
@Singleton
public class BloodCompassInteraction extends SkillInteraction<BloodCompass> {

    static final ActorKey<BukkitTask> DRAWING = ActorKey.keptOnDeath("blood_compass:drawing");

    private final Champions champions;
    private final ActorStateStore state;

    @Inject
    BloodCompassInteraction(BloodCompass skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                            ActorStateStore state, ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.champions = champions;
        this.state = state;
        addStartCondition(drops.weaponDropped());
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        state.remove(player.getUniqueId(), DRAWING).ifPresent(BukkitTask::cancel);

        final double range = skill.stat(player, SkillStat.RANGE, skill.getSearchRadius());
        final long glowTicks = Math.round(20 * skill.stat(player, SkillStat.DURATION, skill.getEffectDuration(level)));
        final List<Line> lines = findEnemies(player, level, range);
        if (lines.isEmpty()) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.blood-compass.failed");
            return InteractionResult.Success.ADVANCE;
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 1.0f);
        final BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!drawSegment(player, lines, range, glowTicks)) {
                    state.remove(player.getUniqueId(), DRAWING);
                    cancel();
                }
            }
        }.runTaskTimer(champions, 0L, 1L);
        state.set(player.getUniqueId(), DRAWING, task);
        return InteractionResult.Success.ADVANCE;
    }

    /** One line being drawn toward an enemy, and how far along it the drawing is. */
    static final class Line {
        final Player target;
        final List<Location> points;
        int next;

        Line(Player target, List<Location> points) {
            this.target = target;
            this.points = points;
        }
    }

    List<Line> findEnemies(Player player, int level, double range) {
        List<Player> enemies = UtilPlayer.getNearbyEnemies(player, player.getLocation(), range);
        enemies.sort(Comparator.comparingDouble(p -> p.getLocation().distance(player.getLocation())));
        enemies = enemies.subList(0, Math.min(enemies.size(), skill.getFinalNumLines(level)));

        final List<Line> lines = new ArrayList<>();
        for (Player enemy : enemies) {
            lines.add(new Line(enemy, calculatePoints(player, enemy)));
        }
        return lines;
    }

    /**
     * Draws the next segment of every line.
     *
     * @return true if there are more segments to draw
     */
    private boolean drawSegment(Player player, List<Line> lines, double range, long glowTicks) {
        boolean more = false;
        for (Line line : lines) {
            if (!line.target.isOnline()) continue;
            final List<Location> points = line.points;
            final Location originalTargetLocation = points.getLast();

            if (line.next == points.size() - 2
                    && line.target.getLocation().distance(originalTargetLocation) <= skill.getEscapeRadius()) {
                points.set(points.size() - 1, line.target.getLocation());
            }

            if (line.next < points.size() - 1) {
                createLine(player, points.get(line.next), points.get(line.next + 1), range, glowTicks);
                line.next++;
                more = true;
            }
        }
        return more;
    }

    private List<Location> calculatePoints(Player player, Player enemy) {
        final int numPoints = skill.getNumPoints();
        final List<Location> points = new ArrayList<>();
        final Location start = player.getLocation().add(0, 1.8, 0);
        final Location end = enemy.getLocation().add(0, 1.8, 0);
        final Vector difference = end.toVector().subtract(start.toVector());

        points.add(start);
        for (int i = 1; i <= numPoints; i++) {
            double fraction = (double) i / (numPoints + 1);
            Location point = start.clone().add(difference.clone().multiply(fraction));

            double heightFactor = Math.sin(Math.PI * fraction) * 10;
            double waveFactor = Math.sin(2 * Math.PI * fraction) * 2;
            point.add(0, heightFactor, 0);
            point.add(waveFactor, waveFactor, waveFactor);

            Random random = UtilMath.RANDOM;
            point.add(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
            points.add(point);
        }
        points.add(end);
        return points;
    }

    private void createLine(Player player, Location start, Location end, double range, long glowTicks) {
        final World world = start.getWorld();
        final double distance = start.distance(end);
        if (distance <= 0) {
            return;
        }

        final int points = (int) (distance * 10);
        final Random random = UtilMath.RANDOM;
        for (int i = 0; i <= points; i++) {
            double fraction = (double) i / points;
            Location point = start.clone().add(end.clone().subtract(start).multiply(fraction));
            float size = Math.min(1.5f, 0.5f + random.nextFloat());
            world.spawnParticle(Particle.DUST, point, 1, new Particle.DustOptions(Color.RED, size));
        }

        // The line only marks someone when it ends exactly where they stand, which is when they stayed in the escape radius
        final Player target = world.getPlayers().stream().filter(p -> p.getLocation().equals(end)).findFirst().orElse(null);
        if (target == null) {
            return;
        }

        final List<Player> nearbyAllies = UtilPlayer.getNearbyAllies(player, player.getLocation(), range);
        setGlowing(player, nearbyAllies, target, true);
        player.playSound(player.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f);
        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));

        new BukkitRunnable() {
            @Override
            public void run() {
                setGlowing(player, nearbyAllies, target, false);
            }
        }.runTaskLater(champions, glowTicks);
    }

    private void setGlowing(Player player, List<Player> allies, Player target, boolean glowing) {
        UtilPlayer.setGlowing(player, target, glowing);
        for (Player ally : allies) {
            UtilPlayer.setGlowing(ally, target, glowing);
        }
    }
}
