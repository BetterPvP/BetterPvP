package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import me.mykindos.betterpvp.core.utilities.location.Facing;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Intimidation: enemies near the brute who are looking at them are slowed and see a warning, with a heartbeat each
 * second. Runs on the tick input, as its listener's updater ran every tick; the enemies it watches are kept in the
 * actor scope through death (the skill clears their warning when it is unequipped), instead of a map.
 */
@Singleton
public class IntimidationInteraction extends SkillInteraction<Intimidation> {

    /** The enemies currently warned. */
    static final ActorKey<Set<Player>> WATCHED = ActorKey.keptOnDeath("intimidation:watched");

    private final EffectManager effects;
    private final ActorStateStore state;

    @Inject
    IntimidationInteraction(Intimidation skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                            ActorStateStore state) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.effects = effects;
        this.state = state;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        intimidateNearby(player, level, Bukkit.getCurrentTick() % 20 == 0); // a heartbeat every second
        return InteractionResult.Success.ADVANCE;
    }

    void intimidateNearby(Player player, int level, boolean sounds) {
        final Set<Player> watched = state.get(player.getUniqueId(), WATCHED).orElseGet(() -> {
            final Set<Player> fresh = new HashSet<>();
            state.set(player.getUniqueId(), WATCHED, fresh);
            return fresh;
        });
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        final List<Player> nearbyEnemies = UtilPlayer.getNearbyEnemies(player, player.getLocation(), radius);
        watched.removeIf(enemy -> {
            final boolean remove = !nearbyEnemies.contains(enemy);
            if (remove) {
                UtilPlayer.clearWarningEffect(enemy);
            }
            return remove;
        });

        for (Player enemy : nearbyEnemies) {
            if (enemy.hasLineOfSight(player) && Facing.isInFront(enemy, player.getEyeLocation())) {
                watched.add(enemy);
                UtilPlayer.setWarningEffect(enemy, 1);
                if (sounds) {
                    UtilSound.playSound(enemy, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1f, true);
                }
                effects.addEffect(enemy, player, EffectTypes.SLOWNESS, skill.getName(), skill.getSlownessStrength(), 500, true);
            } else if (watched.remove(enemy)) {
                UtilPlayer.clearWarningEffect(enemy);
            }
        }
    }
}
