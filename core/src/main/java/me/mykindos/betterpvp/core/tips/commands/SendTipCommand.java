package me.mykindos.betterpvp.core.tips.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.tips.Tip;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static me.mykindos.betterpvp.core.utilities.Resources.Font.NEXO;
import static me.mykindos.betterpvp.core.utilities.Resources.Font.SMALL_CAPS;

/**
 * {@code /sendtip <player> <tip>} shows one named tip to a player.
 */
@Singleton
public class SendTipCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> tip;

    private final TipManager tipManager;

    @Inject
    public SendTipCommand(ClientManager clientManager, TipManager tipManager) {
        super(clientManager, "sendtip", "core.command.send-tip.description");
        this.tipManager = tipManager;
        this.tip = CommandArgument.of("tip", StringArgumentType::word)
                .suggests(source -> tipManager.getObjects().keySet().stream());
        anySender(input -> send(input.sender(), input.get(target),
                input.get(tip)), target, tip);
    }

    private void send(CommandSender sender, String targetName, String tipName) {
        final Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.sendtip.target.invalid", Component.text(targetName));
            return;
        }
        final Optional<Tip> found = tipManager.getObject(tipName.toLowerCase());
        if (found.isEmpty()) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.sendtip.tip.invalid", Component.text(tipName));
            return;
        }
        final Tip tip = found.get();
        UtilMessage.message(target, Component.empty());
        UtilMessage.message(target, Component.empty()
                .append(Component.text("<glyph:question_mark_icon>").font(NEXO))
                .appendSpace()
                .append(Component.text("TIP", NamedTextColor.GOLD, TextDecoration.BOLD).font(SMALL_CAPS))
                .appendSpace()
                .append(tip.getComponent()));
        UtilMessage.message(target, Component.empty());
        new SoundEffect(Sound.BLOCK_NOTE_BLOCK_CHIME, 1.5f, 1.0f).play(target);
        UtilMessage.message(sender, "core.prefix.command", "core.command.sendtip.sent", Component.text(tip.getName()), Component.text(target.getName()));
    }
}
