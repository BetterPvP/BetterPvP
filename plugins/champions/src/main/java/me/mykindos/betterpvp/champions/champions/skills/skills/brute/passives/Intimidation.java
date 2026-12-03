package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import me.mykindos.betterpvp.core.utilities.location.Facing;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Singleton
@SkillTags(SkillTag.DEBUFF)
public class Intimidation extends Skill implements PassiveSkill {

    private int radius;
    private int slownessStrength;

    private final AtomicInteger soundTicks = new AtomicInteger(0);
    private final WeakHashMap<Player, Set<Player>> trackedEnemies = new WeakHashMap<>();

    @Inject
    Intimidation(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Intimidation";
    }

    @Override
    public Component[] getDescription(int level) {
        Component rad = getValueComponent(this::getRadius, level, 0);
        Component slowness = Component.text(
                UtilFormat.getRomanNumeral(slownessStrength),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.brute.intimidation.description",
                rad,
                slowness
        );
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        trackedEnemies.put(player, new HashSet<>());
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        if (!trackedEnemies.containsKey(player)) return;
        for (Player tracked : trackedEnemies.get(player)) {
            UtilPlayer.clearWarningEffect(tracked); // Clear them if they are no longer in front
        }
        trackedEnemies.remove(player);
    }

    public int getRadius(int level) {
        return radius + (level - 1);
    }

    @UpdateEvent
    public void onUpdate() {
        final boolean sounds = soundTicks.get() == 0;
        final Iterator<Player> iterator = trackedEnemies.keySet().iterator();
        while (iterator.hasNext()) {
            final Player player = iterator.next();
            if (player == null || !player.isOnline()) {
                iterator.remove(); // Remove if not online
                continue;
            }

            int level = getLevel(player);
            if (level < 0) {
                iterator.remove(); // Remove because unequipped
                continue;
            }

            intimidateNearby(player, level, sounds);
        }

        if (soundTicks.addAndGet(1) >= 20) {
            soundTicks.set(0); // Play sound every second
        }
    }

    public void intimidateNearby(Player player, int level, boolean sounds) {
        double radius = getRadius(level);
        List<Player> nearbyEnemies = UtilPlayer.getNearbyEnemies(player, player.getLocation(), radius);
        trackedEnemies.get(player).removeIf(enemy -> {
            final boolean remove = !nearbyEnemies.contains(enemy);
            if (remove) {
                UtilPlayer.clearWarningEffect(enemy);
            }
            return remove;
        }); // Remove enemies that are no longer nearby

        for (Player enemy : nearbyEnemies) {
            if (enemy.hasLineOfSight(player) && Facing.isInFront(enemy, player.getEyeLocation())) {
                trackedEnemies.get(player).add(enemy); // track
                UtilPlayer.setWarningEffect(enemy, 1);
                if (sounds) {
                    UtilSound.playSound(enemy, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1f, true);
                }

                championsManager.getEffects().addEffect(enemy, player, EffectTypes.SLOWNESS, getName(), slownessStrength, 500, true);
            } else if (trackedEnemies.get(player).remove(enemy)) {
                UtilPlayer.clearWarningEffect(enemy); // Clear them if they are no longer in front
            }
        }
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        radius = getConfig("radius", 3, Integer.class);
        slownessStrength = getConfig("slownessStrength", 1, Integer.class);
    }
}
