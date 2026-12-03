package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class ExcessiveForce extends Skill implements InteractSkill, CooldownSkill, Listener, OffensiveSkill {

    /**
     * Players using this ability mapped to their expiration time.
     * <p>
     * When the player uses this ability, we calculate the time, in milliseconds, in the future when the ability should
     * expire then store that value here.
     * <p>
     * See {@link #activate(Player, int)} for where that calculation is done.
     */
    private final WeakHashMap<Player, Long> active = new WeakHashMap<>();

    /**
     * An action bar component to show the remaining duration of excessive force.
     * <p>
     * Calculates the remaining time left based on the current time and the expiration time stored in {@link #active}.
     */
    private final PermanentComponent durationActionBar = new PermanentComponent(
            gamer -> {
                final @Nullable Player player = gamer.getPlayer();
                if (player == null) return null;

                int level = getLevel(gamer.getPlayer());
                if (level <= 0) return null;

                if (!active.containsKey(gamer.getPlayer())) return null;
                long timeLeftInMillis = active.get(player) - System.currentTimeMillis();

                // If true, ability has expired and `active` will be updated in the #onUpdate method within a couple ticks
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
    ExcessiveForce(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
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

    // entrypoint
    @Override
    public boolean activate(Player player, int level) {

        // current time + duration in milliseconds = time in future when ability expires
        final long expirationTimeInMillis = System.currentTimeMillis() + (long) (getDuration(level) * 1000L);
        active.put(player, expirationTimeInMillis);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1f, 1.7f);
        return true;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, durationActionBar);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(durationActionBar);
    }

    /**
     * This listener's purpose is to override the default no-knockback behavior of assassin's melee attacks.
     * <p>
     * Note: This might also affect other skills that set no-knockback, but currently there are none.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void setKnockback(DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (event.getDamager() instanceof Player damager) {
            if (active.containsKey(damager)) {
                event.setKnockback(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onKnockback(CustomKnockbackEvent event) {
        if (!event.getDamageEvent().getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!active.containsKey(damager)) return;
        final int level = getLevel(damager);
        if (level <= 0) return;

        event.setMultiplier(event.getMultiplier() * getKnockbackPercent(level));
    }

    /**
     * Monitors active excessive force users and removes them when they expire.
     * Also removes players who no longer have the assassin role.
     */
    @UpdateEvent(delay = 100)
    public void onUpdate() {
        Iterator<Map.Entry<Player, Long>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Player, Long> next = it.next();
            Player player = next.getKey();

            if (!player.isOnline()) {
                it.remove();
                continue;
            }

            // No longer is assassin
            if (!championsManager.getRoles().hasRole(next.getKey(), Role.ASSASSIN)) {
                it.remove();
                continue;
            }

            // No longer has the skill
            if (getLevel(player) <= 0) {
                it.remove();
                continue;
            }

            // Remove ability if it expires
            if (next.getValue() - System.currentTimeMillis() <= 0) {
                it.remove();
                doWhenExcessiveForceExpires(player);
            }
        }
    }

    /**
     * Cleans up cooldowns and notifies the player when their excessive force duration ends naturally.
     * <p>
     * Non-natural expirations (like losing assassin role or logging off) are handled in {@link #onUpdate()}.
     */
    private void doWhenExcessiveForceExpires(@NotNull Player player) {
        int level = getLevel(player);
        if (level <= 0) return;  // #onUpdate already checks this, but just in case

        championsManager.getCooldowns().removeCooldown(player, getName(), true);
        championsManager.getCooldowns().use(player,
                getName(),
                getCooldown(player, level),
                showCooldownFinished(),
                true,
                isCancellable(),
                this::shouldDisplayActionBar);

        // Notify
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.ended", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return !active.containsKey(gamer.getPlayer());  // only show if the player is actively NOT using the skill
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
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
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
