package me.mykindos.betterpvp.core.command.commands.admin.zone;

import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the {@code /zone} replies a player got as the English text they would see, through core's translation bundle.
 */
final class ZoneReplies {

    private static boolean registered;

    private ZoneReplies() {
    }

    static synchronized void registerBundle() {
        if (!registered) {
            TranslationService.registerGlobalTranslator();
            TranslationService.translator().registerBundle(ZoneReplies.class.getClassLoader(), "translations.core");
            registered = true;
        }
    }

    /** Each reply in English, prefix included, such as {@code Zones> No zones are registered.}. */
    static List<String> lines(PlayerMock player) {
        final List<String> lines = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(Translations.render(message, (String) null)));
        }
        return lines;
    }
}
