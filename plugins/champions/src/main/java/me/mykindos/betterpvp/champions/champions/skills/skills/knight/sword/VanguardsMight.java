package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.VanguardsMightAbilityPhase;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.VanguardsMightData;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.model.ProgressBar;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Vanguard's Might: raise a sword to absorb damage into a charge, then turn the charge into strength. It runs as
 * {@link VanguardsMightInteraction}; this class holds its config, description and action bars, which read the running
 * execution.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.OFFENSIVE, SkillTag.DEFENSIVE})
public class VanguardsMight extends Skill implements CooldownSkill, ChannelledSkill {

    private final RunningSkills running;

    /**
     * While the player is channeling (i.e. blocking with a sword), they will see a number percentage in the action bar.
     * This is intended to look similar to what Zarya from ow sees.
     */
    private final PermanentComponent channelPhaseActionBar = new PermanentComponent(
            gamer -> {
                final @Nullable VanguardsMightData abilityData = getValidAbilityData(gamer, VanguardsMightAbilityPhase.CHANNELING);
                if (abilityData == null) return null;

                final int chargeAsPercentage = (int) (abilityData.getCharge() * 100);

                // ex: Charge: 5%
                return createComponentMessage("Charge", String.valueOf(chargeAsPercentage), "%");
            }
    );

    /**
     * While the player is in the transference phase, they will see a long and fast charging progress bar.
     * Purely cosmetic, this is intended to look like the player is transferring their charge into a strength effect.
     */
    private final PermanentComponent transferencePhaseActionBar = new PermanentComponent(
            gamer -> {
                final @Nullable VanguardsMightData abilityData = getValidAbilityData(gamer, VanguardsMightAbilityPhase.TRANSFERENCE);
                if (abilityData == null) return null;

                ProgressBar progressBar = ProgressBar.withLength(abilityData.getTransferenceCharge(), 25);
                return progressBar.build();
            }
    );

    /**
     * Simply displays the time left for the strength effect in seconds.
     */
    private final PermanentComponent strengthEffectActionBar = new PermanentComponent(
            gamer -> {
                final @Nullable VanguardsMightData abilityData = getValidAbilityData(gamer, VanguardsMightAbilityPhase.STRENGTH_EFFECT);
                if (abilityData == null) return null;

                final String timeLeft = UtilFormat.formatNumber(abilityData.getStrengthEffectTimeLeft(), 1, true);

                // ex: Strength For: 4.2s
                return createComponentMessage("Strength For", timeLeft, "s");
            }
    );

  // In milliseconds

    @Getter(AccessLevel.PACKAGE)
    private double passiveChargePerSecond;
    @Getter(AccessLevel.PACKAGE)
    private double chargePerDamageTaken;
    @Getter(AccessLevel.PACKAGE)
    private double blockDuration;
    @Getter(AccessLevel.PACKAGE)
    private double transferencePhaseDuration;
    @Getter(AccessLevel.PACKAGE)
    private int strengthLevel;
    private double maxStrengthDuration;
    private double maxStrengthDurationIncreasePerLevel;
    @Getter(AccessLevel.PACKAGE)
    private double noDamageAbsorbedMessageDuration;
    private double damageReduction;
    private double damageReductionIncreasePerLevel;

    @Inject
    VanguardsMight(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.running = running;
    }

    @Override
    public String getName() {
        return "Vanguards Might";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = getValueComponent(this::getDamageReduction, level, 100, 0, "%");
        Component duration = getValueComponent(this::getMaxStrengthDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.vanguards-might.description",
                reduction,
                duration,
                cooldown
        );
    }

    double getDamageReduction(int level) {
        return damageReduction + ((level - 1) * damageReductionIncreasePerLevel);
    }

    /**
     * A helper method used only to create the action bars for this skill.
     */
    private @Nullable VanguardsMightData getValidAbilityData(Gamer gamer, VanguardsMightAbilityPhase phase) {
        final Player player = gamer.getPlayer();
        if (!(gamer.isOnline() && isHolding(player))) return null;

        final VanguardsMightData abilityData = running.context(player, this)
                .map(context -> context.getOrNull(VanguardsMightInteraction.DATA)).orElse(null);
        if (abilityData == null || !phase.equals(abilityData.getPhase())) return null;

        return abilityData;
    }

    /**
     * A helper method used to construct an adventure component given a few strings. This method is only used in
     * the action bars above.
     * <p>
     * The returned component will be in this format:
     * <code>`label`: `numberValue``symbol`</code>
     * <p>
     * Example:
     * <code>Charge: 5%</code>
     */
    private @NotNull Component createComponentMessage(String label, String numberValue, String symbol) {
        return Component.text(label + ":" + " ").color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(Component.text(numberValue).color(NamedTextColor.GREEN).decoration(TextDecoration.BOLD, false))
                .append(Component.text(symbol).color(NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false));
    }

    /**
     * Calculates the maximum strength duration based on the skill level.
     * After channeling, the player will gain strength for up to this duration.
     * The higher ability charge, the longer the duration.
     */
    double getMaxStrengthDuration(int level) {
        return maxStrengthDuration + ((level - 1) * maxStrengthDurationIncreasePerLevel);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, channelPhaseActionBar);
        gamer.getActionBar().add(900, transferencePhaseActionBar);
        gamer.getActionBar().add(900, strengthEffectActionBar);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(channelPhaseActionBar);
        gamer.getActionBar().remove(transferencePhaseActionBar);
        gamer.getActionBar().remove(strengthEffectActionBar);
    }

    // Need to make sure the action bar is displayed only when we want it to; things can get messy otherwise
    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        final boolean raised = running.context(gamer.getPlayer(), this)
                .map(context -> context.has(VanguardsMightInteraction.RAISED_AT)).orElse(false);
        return !raised && isHolding(gamer.getPlayer());
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public boolean isDelayedSkill() {
        return true;
    }

    @Override
    public void loadSkillConfig() {
        passiveChargePerSecond = getConfig("passiveChargePerSecond ", 0.5, Double.class);
        chargePerDamageTaken = getConfig("chargePerDamageTaken", 2.0, Double.class);
        blockDuration = getConfig("blockDuration", 3.0, Double.class);
        transferencePhaseDuration = getConfig("transferencePhaseDuration", 0.5, Double.class);
        strengthLevel = getConfig("strengthLevel", 1, Integer.class);
        maxStrengthDuration = getConfig("maxStrengthDuration", 3.0, Double.class);
        maxStrengthDurationIncreasePerLevel = getConfig("maxStrengthDurationIncreasePerLevel", 2.5, Double.class);
        noDamageAbsorbedMessageDuration = getConfig("noDamageAbsorbedMessageDuration", 2.0, Double.class);
        damageReduction = getConfig("damageReduction", 0.7, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 0.0, Double.class);
    }

}
