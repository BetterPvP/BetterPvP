package me.mykindos.betterpvp.core.item.component.impl.socketables.runes;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.components.professions.PlayerProgressionExperienceEvent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.forestwright.ForestwrightRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.forestwright.ForestwrightRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster.HookmasterRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster.HookmasterRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.stonecaller.StonecallerRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.stonecaller.StonecallerRuneHandler;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * The three profession runes share one handler shape, so they are checked together. Their constructors are
 * package-private, hence the reflection.
 */
@DisplayName("Profession runes add experience in their own profession only")
class ProfessionRuneHandlersTest {

    @ParameterizedTest(name = "{0} in {2}")
    @DisplayName("holding the rune adds 15% experience in its profession, and nothing elsewhere or without it")
    @CsvSource({
            "ForestwrightRune, ForestwrightRuneHandler, Woodcutting",
            "HookmasterRune, HookmasterRuneHandler, Fishing",
            "StonecallerRune, StonecallerRuneHandler, Mining",
    })
    void addsExperienceInItsProfession(String runeName, String handlerName, String profession) throws Exception {
        final Class<?> runeType = switch (runeName) {
            case "ForestwrightRune" -> ForestwrightRune.class;
            case "HookmasterRune" -> HookmasterRune.class;
            default -> StonecallerRune.class;
        };
        final Class<?> handlerType = switch (handlerName) {
            case "ForestwrightRuneHandler" -> ForestwrightRuneHandler.class;
            case "HookmasterRuneHandler" -> HookmasterRuneHandler.class;
            default -> StonecallerRuneHandler.class;
        };
        final Socketable rune = construct(runeType, (Provider<?>) () -> null);
        // The percentage is only read from config on reload, so set the configured default directly.
        final Field percent = runeType.getDeclaredField("percent");
        percent.setAccessible(true);
        percent.setDouble(rune, 0.15);
        final ComponentLookupService lookup = lookup();
        final Listener handler = construct(handlerType, rune, lookup);
        final Method onEquip = handlerType.getMethod("onEquip", PlayerProgressionExperienceEvent.class);

        assertEquals(115.0, gain(handler, onEquip, socketed(lookup, rune), profession), 1e-9);
        assertEquals(115.0, gain(handler, onEquip, socketed(lookup, rune), profession.toUpperCase()), 1e-9);
        assertEquals(100.0, gain(handler, onEquip, socketed(lookup, rune), "Farming"));
        assertEquals(100.0, gain(handler, onEquip, plain(), profession));
    }

    private static double gain(Listener handler, Method onEquip, ItemStack hand, String profession) throws Exception {
        final Player player = holding(mock(Player.class), hand);
        final PlayerProgressionExperienceEvent event = new PlayerProgressionExperienceEvent(player, profession, 100.0,
                5, 5, false);
        onEquip.invoke(handler, event);
        return event.getGainedExp();
    }

    @SuppressWarnings("unchecked")
    private static <T> T construct(Class<?> type, Object... arguments) throws ReflectiveOperationException {
        final Constructor<?> constructor = type.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        return (T) constructor.newInstance(arguments);
    }
}
