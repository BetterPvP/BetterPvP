package me.mykindos.betterpvp.clans.clans.commands;

import dagger.multibindings.IntoSet;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every {@code /clan} sub-command is bound into the set exactly once, so a new one can't be left out without notice.
 * Sub-commands nested in another sub-command (the bank's withdraw and deposit) are that command's constructor
 * parameters instead.
 */
class ClanCommandsModuleTest {

    @Test
    void everySubCommandIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(ClanCommandsModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(IntoSet.class))
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());
        final Set<Class<?>> subCommands = new Reflections(getClass().getPackageName() + ".subcommands")
                .getSubTypesOf(ClanSubCommand.class).stream()
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && type.getEnclosingClass() == null)
                .collect(Collectors.toSet());

        assertEquals(bound.size(), Set.copyOf(bound).size(), "A sub-command is bound twice");
        assertEquals(subCommands, Set.copyOf(bound));
    }

}
