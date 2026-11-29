package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.BuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@Singleton
@BPvPListener
public class Adrenaline extends Skill implements PassiveSkill, Listener, BuffSkill, OffensiveSkill {

    private double speedOneHealth;
    private double speedOneHealthIncreasePerLevel;
    private double speedTwoHealth;
    private double speedTwoHealthIncreasePerLevel;

    private final Set<Player> trackedPlayers = Collections.newSetFromMap(new WeakHashMap<>());

    @Inject
    Adrenaline(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Adrenaline";
    }

    @Override
    public Component[] getDescription(int level) {
        Component speedOne = getValueComponent(this::getSpeedOneHealth, level, 100, 0, "%");
        Component speedTwo = getValueComponent(this::getSpeedTwoHealth, level, 100, 0, "%");
        return Translations.componentLines(
                "champions.skill.brute.adrenaline.description",
                speedOne,
                speedTwo
        );
    }

    public double getSpeedOneHealth(int level) {
        return speedOneHealth + ((level - 1) * speedOneHealthIncreasePerLevel);
    }

    public double getSpeedTwoHealth(int level) {
        return speedTwoHealth + ((level - 1) * speedTwoHealthIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @UpdateEvent(delay = 100)
    public void giveSpeed() {
        for (Player player : trackedPlayers) {
            if (player != null && player.isOnline()) {
                int level = getLevel(player);
                if (level > 0) {
                    double healthThresholdSpeedOne = getSpeedOneHealth(level) * UtilPlayer.getMaxHealth(player);
                    double healthThresholdSpeedTwo = getSpeedTwoHealth(level) * UtilPlayer.getMaxHealth(player);

                    if (player.getHealth() <= healthThresholdSpeedTwo) {
                        // Player should have Speed II
                        championsManager.getEffects().addEffect(player, player, EffectTypes.SPEED, getName(), 2, 150, true);
                    } else if (player.getHealth() <= healthThresholdSpeedOne) {
                        // Player should have Speed I
                        championsManager.getEffects().addEffect(player, player, EffectTypes.SPEED, getName(), 1, 150, true);
                    } else {
                        // Remove Speed effect if present
                        championsManager.getEffects().removeEffect(player, EffectTypes.SPEED, getName());
                    }
                }
            }
        }
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        trackedPlayers.remove(player);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        trackedPlayers.add(player);
    }

    @Override
    public void loadSkillConfig() {
        speedOneHealth = getConfig("speedOneHealth", 0.50, Double.class);
        speedOneHealthIncreasePerLevel = getConfig("speedOneHealthIncreasePerLevel", 0.10, Double.class);
        speedTwoHealth = getConfig("speedTwoHealth", 0.20, Double.class);
        speedTwoHealthIncreasePerLevel = getConfig("speedTwoHealthIncreasePerLevel", 0.10, Double.class);
    }
}
