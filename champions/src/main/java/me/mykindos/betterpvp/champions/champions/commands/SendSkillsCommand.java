package me.mykindos.betterpvp.champions.champions.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

@Singleton
public class SendSkillsCommand extends Command {

    private final Champions champions;
    private final RoleManager roleManager;
    private final BuildManager buildManager;

    private final CooldownManager cooldownManager;

    @Inject
    SendSkillsCommand(Champions champions, RoleManager roleManager, BuildManager buildManager, CooldownManager cooldownManager) {
        this.champions = champions;
        this.roleManager = roleManager;
        this.buildManager = buildManager;
        this.cooldownManager = cooldownManager;
        this.aliases.addAll(List.of("sendskill", "sendbuild"));
    }

    @Override
    public String getName() {
        return "sendskills";
    }

    @Override
    public String getDescription() {
        return "champions.command.send-skills.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if(!cooldownManager.use(player, getName(), 15d, false, true)){
            UtilMessage.message(player, "core.prefix.skills", "champions.command.sendskills.wait");
            return;
        }
        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();

            Role role = roleManager.getRole(player).orElse(null);
            RoleBuild build = role == null ? null : builds.getActiveBuilds().get(role.getName());
            if (build != null) {
                Component messageComponent = Translations.component("champions.command.sendskills.my-build", role.getDisplayName()).color(NamedTextColor.WHITE).decoration(TextDecoration.UNDERLINED, true)
                        .hoverEvent(HoverEvent.showText(build.getBuildComponent()));
                UtilServer.runTaskAsync(champions, () -> UtilServer.callEvent(new ChatSentEvent(player, client.getGamer().getChatChannel(), Component.empty(), messageComponent)));
            }
        }
    }
}
