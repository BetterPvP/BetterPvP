package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.listener.loader.CoreListenerLoader;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackService;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

@Singleton
public class CoreCommand extends Command implements IConsoleCommand {

    @Inject
    CoreCommand(ReloadCommand reload, PublishManifestCommand publishManifest) {
        subCommands.addAll(List.of(reload, publishManifest));
    }

    @Override
    public String getName() {
        return "core";
    }

    @Override
    public String getDescription() {
        return "core.command.core.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Singleton
    static class ReloadCommand extends Command implements IConsoleCommand {

        private final Core core;
        private final CoreCommandLoader commandLoader;
        private final CoreListenerLoader listenerLoader;
        private final TipManager tipManager;
        private final ResourcePackService resourcePackService;
        private final SchematicService schematicService;
        private final RuleManager ruleManager;

        @Inject
        ReloadCommand(Core core, CoreCommandLoader commandLoader, CoreListenerLoader listenerLoader,
                      TipManager tipManager, ResourcePackService resourcePackService,
                      SchematicService schematicService, RuleManager ruleManager) {
            this.core = core;
            this.commandLoader = commandLoader;
            this.listenerLoader = listenerLoader;
            this.tipManager = tipManager;
            this.resourcePackService = resourcePackService;
            this.schematicService = schematicService;
            this.ruleManager = ruleManager;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "core.command.reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            core.reload();
            core.getReloadables().forEach(Reloadable::reload);

            commandLoader.reload(core.getClass().getPackageName());
            tipManager.reloadTips(core);
            resourcePackService.reload();
            ruleManager.reload(core);
            schematicService.clearCache();

            UtilMessage.message(sender, "core.prefix.core", "core.command.core.reload.success");
        }

        @Override
        public Rank getRequiredRank() {
            return Rank.ADMIN;
        }


    }

    @Singleton
    static class PublishManifestCommand extends Command implements IConsoleCommand {

        private final ManifestPublisher manifestPublisher;
        private final ClientManager clientManager;

        @Inject
        PublishManifestCommand(ManifestPublisher manifestPublisher, ClientManager clientManager) {
            this.manifestPublisher = manifestPublisher;
            this.clientManager = clientManager;
        }

        @Override
        public String getName() {
            return "publishmanifest";
        }

        @Override
        public String getDescription() {
            return "Re-publish the game content manifest to the database";
        }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            clientManager.sendMessageToRank(
                    "Core",
                    Component.empty()
                            .append(Component.text(sender.getName(), NamedTextColor.YELLOW))
                            .append(Component.text(" is publishing the game manifest... This can take up to a few minutes.")),
                    Rank.ADMIN
            );
            manifestPublisher.publish();
        }

        @Override
        public Rank getRequiredRank() {
            return Rank.ADMIN;
        }
    }
}
