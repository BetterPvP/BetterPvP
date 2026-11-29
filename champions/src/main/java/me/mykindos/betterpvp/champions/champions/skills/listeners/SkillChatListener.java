package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.SkillDisplayConfig;
import me.mykindos.betterpvp.champions.properties.ChampionsProperty;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatReceivedEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@BPvPListener
public class SkillChatListener implements Listener {

    private final ChampionsSkillManager skillManager;
    private final ClientManager clientManager;
    private final TypedConfig<SkillDisplayConfig> config;

    @Inject
    SkillChatListener(ChampionsSkillManager skillManager, ClientManager clientManager,
                      TypedConfig<SkillDisplayConfig> config) {
        this.skillManager = skillManager;
        this.clientManager = clientManager;
        this.config = config;
    }

    /**
     * Show a preview of the skill when hovering over the skill name in chat
     *
     * @param event - ChatSentEvent
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onChat(ChatReceivedEvent event) {
        if (event.isCancelled()) return;
        if (!config.get().isChatPreview()) return;
        if (event.getChannel() != ChatChannel.SERVER) return;

        Gamer gamer = clientManager.search().online(event.getTarget()).getGamer();
        Optional<Boolean> skillChatPreviewOptional = gamer.getProperty(ChampionsProperty.SKILL_CHAT_PREVIEW);
        if (skillChatPreviewOptional.isPresent()) {
            boolean skillChatPreview = skillChatPreviewOptional.get();
            if (!skillChatPreview) return;
        }

        String messageText = PlainTextComponentSerializer.plainText().serialize(event.getMessage());
        for (Map.Entry<String, Skill> entry : skillManager.getObjects().entrySet()) {
            if (!messageText.toLowerCase().contains(entry.getKey().toLowerCase())) continue;
            int index = messageText.toLowerCase().indexOf(entry.getKey().toLowerCase());
            Skill skill = entry.getValue();

            final Component[] lines = skill.getDescription(1);
            final List<Component> styled = Arrays.stream(lines)
                    .map(c -> c.colorIfAbsent(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))
                    .toList();
            final Component text = Component.join(JoinConfiguration.newlines(), styled);
            Component skillComponent = Component.text(messageText.substring(index, index + skill.getName().length()))
                    .color(NamedTextColor.GREEN).decorate(TextDecoration.UNDERLINED)
                    .hoverEvent(HoverEvent.showText(text));

            Component newComponent = Component.text(messageText.substring(0, index))
                    .append(skillComponent)
                    .append(Component.empty())
                    .append(Component.text(messageText.substring(index + skill.getName().length())))
                    .color(NamedTextColor.WHITE);


            event.setMessage(newComponent);
            return;
        }

    }
}
