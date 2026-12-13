package me.mykindos.betterpvp.core.chat.channels;

import org.bukkit.entity.Player;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Checks for chat channels. {@link IChatChannel#getAudience} throws unless a channel overrides it, because only the
 * server channel has its audience answered elsewhere, so a channel that forgets would throw in a live chat.
 */
public final class ChatChannelChecks {

    private ChatChannelChecks() {
    }

    /**
     * The concrete chat channels under {@code packagePrefix} that do not say who hears them, by class name. Empty when
     * every channel but the server channel overrides {@link IChatChannel#getAudience}.
     */
    public static Set<String> withoutAudience(String packagePrefix) {
        return new Reflections(packagePrefix).getSubTypesOf(IChatChannel.class).stream()
                .filter(type -> type.getPackageName().startsWith(packagePrefix))
                .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                .filter(type -> type != ServerChatChannel.class)
                .filter(ChatChannelChecks::inheritsDefaultAudience)
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean inheritsDefaultAudience(Class<?> type) {
        try {
            return type.getMethod("getAudience", Player.class).getDeclaringClass() == IChatChannel.class;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
