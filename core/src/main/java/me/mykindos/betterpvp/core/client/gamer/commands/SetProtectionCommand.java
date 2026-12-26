package me.mykindos.betterpvp.core.client.gamer.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@Singleton
public class SetProtectionCommand extends BrigadierCommand {
    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<Double> minutes = CommandArgument.of("minutes", () -> DoubleArgumentType.doubleArg(0));

    private final EffectManager effectManager;

    @Inject
    public SetProtectionCommand(ClientManager clientManager, EffectManager effectManager) {
        super(clientManager, "setprotection", "core.command.set-protection.description");
        this.effectManager = effectManager;
        playerOnly(input -> setProtection(input.player(), input.get(target), input.get(minutes)), target, minutes);
    }

    private void setProtection(Player player, String targetName, double minutes) {
        clientManager.search().offline(targetName).thenAccept(clientOptional -> {
            if (clientOptional.isEmpty()) {
                UtilMessage.message(player, "core.prefix.protection", "core.command.protection.invalid_player",
                        Component.text(targetName, NamedTextColor.YELLOW));
                return;
            }

            long newDuration = (long) (minutes * 60 * 1000L);
            String timeString = UtilTime.getTime(newDuration, 1);
            Client target = clientOptional.get();

            target.getGamer().saveProperty(GamerProperty.REMAINING_PVP_PROTECTION, newDuration);
            Player targetPlayer = Bukkit.getPlayer(target.getUniqueId());
            if (targetPlayer != null) {
                effectManager.removeEffect(targetPlayer, EffectTypes.PROTECTION);
                effectManager.addEffect(targetPlayer, EffectTypes.PROTECTION, newDuration);
                UtilMessage.message(targetPlayer, "core.prefix.protection", "core.command.setprotection.target_set",
                        Component.text(timeString, NamedTextColor.GREEN));
            }

            clientManager.sendMessageToRank("core.prefix.protection",
                    Translations.component("core.command.setprotection.broadcast",
                            Component.text(player.getName(), NamedTextColor.YELLOW),
                            Component.text(target.getName(), NamedTextColor.YELLOW),
                            Component.text(timeString, NamedTextColor.GREEN)
                    ),
                    Rank.TRIAL_MOD);
        });

    }

}
