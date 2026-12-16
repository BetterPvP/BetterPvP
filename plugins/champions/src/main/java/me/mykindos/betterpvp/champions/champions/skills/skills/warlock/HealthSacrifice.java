package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The refusal the Warlock's health-costing skills (Blood Barrier, Bloodshed, Cleanse, Clone, Tormented Soil) had in
 * {@code canUse}: a use that would leave the warlock at 1 health or less is refused with a message, before any cost is
 * paid. Their interactions call it from {@code beforeCosts}, the same step.
 */
public final class HealthSacrifice {

    private HealthSacrifice() {
    }

    /**
     * @param reduction the health the use would take
     * @return a failed result after telling the player, when they can't afford it; null when they can
     */
    public static @Nullable InteractionResult refuse(@NotNull Player player, @NotNull Skill skill, int level,
                                                     double reduction) {
        if (player.getHealth() - reduction > 1) {
            return null;
        }
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.not-enough-health",
                skill.getDisplayName().color(NamedTextColor.GREEN),
                Component.text(String.valueOf(level), NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }
}
