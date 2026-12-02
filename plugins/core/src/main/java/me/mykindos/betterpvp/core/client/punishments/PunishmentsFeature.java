package me.mykindos.betterpvp.core.client.punishments;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.punishments.commands.LegacyPunishmentCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PlayerPunishmentHistoryCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PunishCommand;
import me.mykindos.betterpvp.core.client.punishments.rules.commands.RuleCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Punishments: enforcing bans, mutes and build locks, punishing players by rule, the legacy {@code /lp} commands,
 * punishment history and the rules list.
 */
public final class PunishmentsFeature implements Feature {

    private final PunishmentListener listener;
    private final List<Command> commands;

    @Inject
    PunishmentsFeature(PunishmentListener listener, LegacyPunishmentCommand legacy,
                       PlayerPunishmentHistoryCommand history, PunishCommand punish, RuleCommand rules) {
        this.listener = listener;
        this.commands = List.of(legacy, history, punish, rules);
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
