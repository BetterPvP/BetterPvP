package me.mykindos.betterpvp.core.scene.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * {@code /npc remove <id>} removes one NPC by its id.
 */
@Singleton
@BrigadierSubCommand(NPCCommand.class)
public class NPCRemoveCommand extends BrigadierCommand {

    private final CommandArgument<Integer> id;

    private final SceneObjectRegistry registry;

    @Inject
    public NPCRemoveCommand(ClientManager clientManager, SceneObjectRegistry registry) {
        super(clientManager, "remove", "core.command.n-p-c-remove.description");
        this.registry = registry;
        this.id = CommandArgument.of("id", IntegerArgumentType::integer)
                .suggestsWith((context, builder) -> {
                    registry.getObjects(NPC.class).forEach(npc -> builder.suggest(npc.getId()));
                    return builder.buildFuture();
                });
        anySender(this::run, id);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        final int id = input.get(this.id);
        final NPC npc = registry.getObject(id, NPC.class);
        if (npc == null) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.npc.remove.not_found", Component.text(id));
            return;
        }
        npc.remove();
        UtilMessage.message(sender, "core.prefix.command", "core.command.npc.remove.success", Component.text(id));
    }
}
