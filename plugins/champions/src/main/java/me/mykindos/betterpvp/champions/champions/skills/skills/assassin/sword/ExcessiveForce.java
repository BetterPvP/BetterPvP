package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;


import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Excessive Force: its config, description and duration display. What it does is {@link ExcessiveForceInteraction}.
 * While it is active, when it runs out is kept in the actor scope; it survives death, as the listener's map did, and
 * is dropped when the player unequips the skill (or changes class) or quits.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.OFFENSIVE})
public class ExcessiveForce extends Skill implements CooldownSkill {

    /** When the player's Excessive Force runs out, while it is active. */
    static final ActorKey<Long> ACTIVE = ActorKey.keptOnDeath("excessive-force:until");

    private final ActorStateStore state;

    /**
     * An action bar component to show the remaining duration of excessive force.
     * <p>
     * Calculates the remaining time left based on the current time and the expiration time kept under {@link #ACTIVE}.
     */
    private final PermanentComponent durationActionBar = new PermanentComponent(
            gamer -> {
                final @Nullable Player player = gamer.getPlayer();
                if (player == null) return null;

                int level = getLevel(gamer.getPlayer());
                if (level <= 0) return null;

                final Long until = getState().get(player.getUniqueId(), ACTIVE).orElse(null);
                if (until == null) return null;
                long timeLeftInMillis = until - System.currentTimeMillis();

                // If true, ability has expired and will be ended by the interaction within a couple ticks
                if (timeLeftInMillis <= 0) return null;
                double timeLeftInSeconds = timeLeftInMillis / 1000.0D;
                final String timeLeftWithOneDecimalPlace = UtilFormat.formatNumber(timeLeftInSeconds, 1);

                // ex: Excessive Force: 2.6s
                return Component.empty().color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                        .append(getDisplayName())
                        .append(Component.text(": "))
                        .append(Component.text(timeLeftWithOneDecimalPlace + "s").color(NamedTextColor.GREEN).decoration(TextDecoration.BOLD, false));
            }
    );


    private double baseDuration;
    private double durationIncreasePerLevel;

    private double baseKnockbackPercent;
    private double knockbackPercentIncreasePerLevel;

    @Inject
    ExcessiveForce(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    private ActorStateStore getState() {
        return state;
    }

    @Override
    public String getName() {
        return "Excessive Force";
    }


    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.excessive-force.description",
                duration,
                cooldown
        );
    }

    /**
     * The duration of the excessive force ability for the given level.
     */
    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    public double getKnockbackPercent(int level) {
        return baseKnockbackPercent + (level - 1) * knockbackPercentIncreasePerLevel;
    }

    /**
     * @return whether the player's Excessive Force is active
     */
    boolean isActive(Player player) {
        return player != null && state.get(player.getUniqueId(), ACTIVE).isPresent();
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, durationActionBar);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        // Unequipping it, or changing class, ends it without starting the cooldown again, as the listener's loop did
        state.remove(player.getUniqueId(), ACTIVE);
        gamer.getActionBar().remove(durationActionBar);
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return !isActive(gamer.getPlayer());  // only show if the player is actively NOT using the skill
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        final double calculatedCooldown = cooldown - ((level - 1) * cooldownDecreasePerLevel);
        final double calculatedDuration = getDuration(level);

        return calculatedCooldown - calculatedDuration;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 2.5, Double.class);
        durationIncreasePerLevel = getConfig("durationPerLevel", 0.5, Double.class);

        baseKnockbackPercent = getConfig("baseKnockbackPercent", 0.75, Double.class);
        knockbackPercentIncreasePerLevel = getConfig("knockbackPercentIncreasePerLevel", 0.0, Double.class);
    }
}
