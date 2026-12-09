package me.mykindos.betterpvp.core.client.punishments;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.punishments.commands.LegacyPunishmentCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PlayerPunishmentHistoryCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PunishCommand;
import me.mykindos.betterpvp.core.client.punishments.rules.commands.RuleCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Punishments: enforcing bans, mutes and build locks, punishing players by rule, the legacy {@code /lp} commands,
 * punishment history and the rules list.
 */
public final class PunishmentsFeature extends BaseFeature {

    @Inject
    PunishmentsFeature(PunishmentListener listener, LegacyPunishmentCommand legacy,
                       PlayerPunishmentHistoryCommand history, PunishCommand punish, RuleCommand rules) {
        listen(listener);
        command(legacy, history, punish, rules);
    }
}
