package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A Mage passive that is toggled on and off by dropping a weapon, and drains energy while it is on: Arctic Armour,
 * Immolate and Void. They were {@code ActiveToggleSkill}s, whose set of active players and timers this keeps per mage
 * in the {@link ActorStateStore} instead; {@link MageToggleInteraction} toggles and ticks them. Dying or quitting
 * drops the state, which turns the toggle off.
 */
public abstract class MageToggle extends Skill implements ActiveToggledSkill, EnergySkill {

    private final ActorStateStore state;
    private final ActorKey<Map<String, Long>> active;

    protected MageToggle(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
        this.active = ActorKey.of("mage_toggle:" + getName());
    }

    /**
     * @return the translation key of the message the mage sees when it turns on
     */
    protected abstract @NotNull String onMessageKey();

    /**
     * Takes away whatever the toggle gives while it is on, once it turns off.
     */
    protected void turnedOff(@NotNull Player player) {
    }

    /** @return whether the toggle is on for the mage */
    public boolean isActive(@NotNull Player player) {
        return state.get(player.getUniqueId(), active).isPresent();
    }

    /** Turns the toggle on, with its timers fresh. */
    void turnOn(@NotNull Player player) {
        state.set(player.getUniqueId(), active, new HashMap<>());
    }

    /**
     * @return whether {@code period} milliseconds have passed since the timer {@code name} last went off (or it never
     * has since the toggle came on), restarting it if so
     */
    boolean due(@NotNull Player player, @NotNull String name, long period) {
        final Map<String, Long> timers = state.get(player.getUniqueId(), active).orElse(null);
        if (timers == null) {
            return false;
        }
        final long now = System.currentTimeMillis();
        if (timers.getOrDefault(name, 0L) >= now) {
            return false;
        }
        timers.put(name, now + period);
        return true;
    }

    void sendOn(@NotNull Player player) {
        UtilMessage.message(player, getClassType().getDisplayName(), onMessageKey(),
                Translations.component("champions.skill.toggle.on").color(NamedTextColor.GREEN));
    }

    /** Turns the toggle off, with a reason if there is one. */
    public void cancel(@NotNull Player player, @Nullable String reason) {
        if (state.remove(player.getUniqueId(), active).isEmpty()) {
            return;
        }
        if (reason == null) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.toggle.off", getDisplayName(),
                    Translations.component("champions.skill.toggle.off-label").color(NamedTextColor.RED));
        } else {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.toggle.off-reason", getDisplayName(),
                    Translations.component("champions.skill.toggle.off-label").color(NamedTextColor.RED),
                    Component.text(reason, NamedTextColor.YELLOW));
        }
        turnedOff(player);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        cancel(player, null);
    }

    public float getEnergyStartCost(int level) {
        // Never below a tenth of the level 1 cost, since levels have no cap
        return (float) Math.max(energyStartCost - ((level - 1) * energyStartCostDecreasePerLevel), energyStartCost * 0.1);
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }
}
