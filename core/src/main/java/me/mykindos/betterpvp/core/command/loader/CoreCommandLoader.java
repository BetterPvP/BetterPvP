package me.mykindos.betterpvp.core.command.loader;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.SubCommand;
import org.reflections.Reflections;

import java.util.Set;

@CustomLog
@Singleton
public class CoreCommandLoader extends CommandLoader {

    @Inject
    CoreCommandLoader(Core plugin, CommandManager commandManager, ClientManager clientManager) {
        super(plugin, commandManager, clientManager);
    }

    public void loadCommands(String packageName) {
        Reflections reflections = new Reflections(packageName);
        Set<Class<? extends Command>> classes = plugin.notRegisteredByFeature(reflections.getSubTypesOf(Command.class));
        loadAll(classes);

        Set<Class<?>> subCommandClasses = plugin.notRegisteredByFeature(reflections.getTypesAnnotatedWith(SubCommand.class));
        loadSubCommands(subCommandClasses);

        plugin.saveConfig();
        log.info("Loaded {} commands for Core", count).submit();
    }

}
