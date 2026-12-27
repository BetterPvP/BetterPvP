package me.mykindos.betterpvp.champions.champions.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.locale.Translations;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

@Singleton
@CustomLog
public class BrigadierSkillsCommand extends BrigadierCommand {

    private final CommandArgument<PlayerSelectorArgumentResolver> target = CommandArgument.of("player", ArgumentTypes::player)
            .requires(source -> this.senderHasRank(source, this.seeOtherPlayerSkillsRank));

    private final RoleManager roleManager;
    private final BuildManager buildManager;

    private Rank seeOtherPlayerSkillsRank;

    @Inject
    public BrigadierSkillsCommand(ClientManager clientManager, RoleManager roleManager, BuildManager buildManager) {
        super(clientManager, "skills", "champions.command.skills.description");
        this.roleManager = roleManager;
        this.buildManager = buildManager;
        getAliases().addAll(List.of("skill", "class"));
        playerOnly(this::showOwn);
        anySender(this::showTarget, target);
    }

    private void showOwn(PlayerInput input) {
        final Player player = input.player();
        final Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            final GamerBuilds builds = gamerBuildsOptional.get();

            final Role role = roleManager.getRole(player).orElse(null);
            final RoleBuild build = role == null ? null : builds.getActiveBuilds().get(role.getName());
            if (build != null) {
                UtilMessage.message(player, "core.prefix.skills", Translations.component("champions.command.skills.your-build").appendNewline().append(build.getBuildComponent()));
            }
        }
    }

    private void showTarget(CommandInput input) throws CommandSyntaxException {
        final Player target = input.get(this.target).resolve(input.context().getSource()).getFirst();
        final CommandSender sender = input.sender();
        final Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(target.getUniqueId().toString());
        if (gamerBuildsOptional.isEmpty()) {
            UtilMessage.message(sender, "core.prefix.skills", "champions.command.skills.no-builds", Component.text(target.getName(), NamedTextColor.YELLOW));
            return;
        }
        final GamerBuilds builds = gamerBuildsOptional.get();
        final Role role = roleManager.getRole(target).orElse(null);
        final RoleBuild build = role == null ? null : builds.getActiveBuilds().get(role.getName());
        if (build != null) {
            UtilMessage.message(sender, "core.prefix.skills", Translations.component("champions.command.skills.target-build", Component.text(target.getName(), NamedTextColor.YELLOW)).appendNewline().append(build.getBuildComponent()));
            return;
        }
    }

    @Override
    public void setConfig(ExtendedYamlConfiguration config) {
        super.setConfig(config);
        String path = getPath() + ".seeOtherPlayerSkillsRank";
        this.seeOtherPlayerSkillsRank = Rank.valueOf(config.getOrSaveString(path, "ADMIN").toUpperCase());

    }
}
