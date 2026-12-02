package me.mykindos.betterpvp.clans.clans.commands;

import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Builds {@code /clan} with every sub-command {@link ClanCommandsModule} binds, for tests in other packages.
 */
public final class CommandFixtures {

    private CommandFixtures() {
    }

    /** {@code /clan} holding the real sub-commands, each built with mocks except the given dependencies. */
    public static @NotNull ClanCommand clanCommand(@NotNull Clans clans, @NotNull ClanManager clanManager,
                                                   @NotNull ClientManager clientManager) {
        final Set<ClanSubCommand> subCommands = new LinkedHashSet<>();
        Arrays.stream(ClanCommandsModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(IntoSet.class))
                .map(method -> method.getParameterTypes()[0])
                .forEach(type -> subCommands.add((ClanSubCommand) MenuProbe.build(type,
                        takenBy(type, clans, clanManager, clientManager))));
        return new ClanCommand(clans, clanManager, clientManager, subCommands);
    }

    /** The given dependencies that one of the type's constructors takes, since MenuProbe refuses any left over. */
    private static Object[] takenBy(Class<?> type, Object... given) {
        final List<Class<?>> parameters = Arrays.stream(type.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .toList();
        return Arrays.stream(given)
                .filter(dependency -> parameters.stream().anyMatch(parameter -> parameter.isInstance(dependency)))
                .toArray();
    }

}
