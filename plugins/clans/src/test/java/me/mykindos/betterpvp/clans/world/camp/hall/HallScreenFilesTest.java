package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextWrap;
import me.mykindos.betterpvp.core.utilities.Resources;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Great Hall's screen files load, and their labels fit their places in every language. */
class HallScreenFilesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    @Test
    void everyPageLoadsAndValidates() throws IOException {
        final GuiScreens screens = screens();

        for (String page : List.of("start", "resources", "build", "settlers")) {
            assertNotNull(screens.definition("clans:hall_" + page), page);
        }
        assertEquals(List.of(), screens.validate());
    }

    @Test
    void theIconOfEveryResourceACostNamesIsDeclared() throws IOException {
        final GuiScreens screens = screens();

        for (String resource : List.of("wood", "stone", "iron")) {
            assertTrue(screens.hasSprite("clans", "hall/" + resource + "_small", 16, 16), resource);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void labelsFitTheirPlaces(String language) throws IOException {
        final Properties texts = new Properties();
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve("translations/clans_" + language + ".properties"))) {
            texts.load(reader);
        }
        final List<String> problems = new ArrayList<>();
        for (String title : List.of("title", "resources.name", "build.name", "settlers.name")) {
            fits(problems, texts, language, "clans.camp.hall." + title, Resources.Font.UI_LARGE, 220);
            fits(problems, texts, language, "clans.camp.hall." + title, Resources.Font.UI, 104);
        }
        fits(problems, texts, language, "clans.camp.hall.back", Resources.Font.UI, 72);
        fits(problems, texts, language, "clans.camp.hall.build.name", Resources.Font.UI, 82);
        // What is left before the third cost
        fits(problems, texts, language, "clans.camp.hall.build.minutes", Resources.Font.UI, 31);
        for (String structure : List.of("workshop", "storehouse", "carpenter", "training_grounds", "fishery", "granary",
                "mill", "tannery", "trade_post", "forge", "treasury", "armory", "banner_stand", "waystone", "war_table",
                "auction_house", "watchtower", "shrine")) {
            fits(problems, texts, language, "clans.camp.structure." + structure + ".name", Resources.Font.UI, 94);
        }
        fits(problems, texts, language, "clans.camp.structure.stand_in.stage", Resources.Font.UI, 94);
        fits(problems, texts, language, "clans.camp.structure.stand_in.description", Resources.Font.UI, 200);
        for (String resource : List.of("wood", "stone", "iron")) {
            fits(problems, texts, language, "clans.camp.resource." + resource, Resources.Font.UI, 70);
        }
        fits(problems, texts, language, "clans.camp.hall.resources.storage", Resources.Font.UI, 110);
        fits(problems, texts, language, "clans.camp.hall.resources.full", Resources.Font.UI, 220);
        fits(problems, texts, language, "clans.camp.hall.resources.food", Resources.Font.UI, 108);
        fits(problems, texts, language, "clans.camp.hall.resources.food.later", Resources.Font.UI, 108);
        fits(problems, texts, language, "clans.camp.hall.settlers.count", Resources.Font.UI, 94);
        fits(problems, texts, language, "clans.camp.hall.settlers.empty.name", Resources.Font.UI, 60);
        fits(problems, texts, language, "clans.camp.hall.settlers.locked.name", Resources.Font.UI, 60);

        assertEquals(List.of(), problems);
    }

    private static void fits(List<String> problems, Properties texts, String language, String key, Key font, int width) {
        final String text = texts.getProperty(key);
        if (text == null || text.isBlank()) {
            problems.add(key + " is missing");
            return;
        }
        final Component shown = Component.text(MessageFormat.format(text, 20, 20)).font(font);
        final List<Component> wrapped = TextWrap.lines(shown, width, 0, Locale.of(language));
        if (wrapped.size() > 1 || wrapped.toString().contains("...")) {
            problems.add(key + " does not fit " + width + " px: " + text);
        }
    }

    private static GuiScreens screens() throws IOException {
        final GuiScreens screens = new GuiScreens(new GuiRegistry(), new DialogSessions(null, null, null));
        screens.load("core", GuiScreens.class);
        final Map<String, String> files = new HashMap<>();
        for (String folder : List.of("gui", "translations")) {
            try (Stream<Path> paths = Files.walk(RESOURCES.resolve(folder))) {
                for (Path path : paths.filter(Files::isRegularFile).toList()) {
                    files.put(RESOURCES.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                }
            }
        }
        screens.load("clans", files);
        return screens;
    }
}
