package me.mykindos.betterpvp.champions.champions.builds.screen;

import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextWrap;
import me.mykindos.betterpvp.core.utilities.Resources;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.DisplayName;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Skill menu screen files")
class SkillScreenFilesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    @Test
    @DisplayName("the class, skill, build and rename screens load and validate")
    void screensValidate() throws IOException {
        final GuiScreens screens = screens();

        assertNotNull(screens.definition("champions:classes"));
        assertNotNull(screens.definition("champions:build_pick"));
        assertNotNull(screens.definition("champions:build"));
        assertNotNull(screens.definition("champions:build_rename"));
        assertEquals(List.of(), screens.validate());
    }

    @Test
    @DisplayName("bound badges are declared, and every skill icon in each size a page draws")
    void boundSpritesDeclared() throws IOException {
        final GuiScreens screens = screens();

        assertTrue(screens.hasSprite("champions", "builds/trait_blur", 22, 22));
        assertTrue(screens.hasSprite("champions", "builds/trait_small_blur", 16, 16));
        final Matcher icons = Pattern.compile("\"icon\": \"(menu/gui/classes/skills/[a-z_]+)\"")
                .matcher(Files.readString(RESOURCES.resolve("gui/assets/skill_icons.json")));
        final List<String> missing = icons.results().map(match -> match.group(1))
                .filter(icon -> !screens.hasSprite("champions", icon, 16, 16) || !screens.hasSprite("champions", icon, 32, 32)
                        || !screens.hasSprite("champions", icon, 48, 48))
                .toList();
        assertEquals(List.of(), missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    @DisplayName("every skill has a short description, and it, the skill names and the labels fit their places")
    void textsFit(String language) throws IOException {
        final Properties texts = texts(language);
        final List<String> problems = new ArrayList<>();
        texts("en").stringPropertyNames().stream().filter(key -> key.startsWith("champions.skill.") && key.endsWith(".summary"))
                .forEach(key -> {
                    fits(problems, texts, language, key, Resources.Font.UI, 118, 4);
                    fits(problems, texts, language, key, Resources.Font.UI, 88, 8);
                    fits(problems, texts, language, key.replace(".summary", ".name"), Resources.Font.UI, 78, 2);
                });
        // The Ranger's bow skills are the only slot with more than six, which its page shows as rows.
        for (String skill : List.of("explosive-arrow", "levitating-shot", "mark-of-the-wolf", "napalm-arrow", "roped-arrow",
                "storm-sphere", "tether-shot", "tri-shot")) {
            fits(problems, texts, language, "champions.skill.ranger." + skill + ".name", Resources.Font.UI, 146, 1);
            fits(problems, texts, language, "champions.skill.ranger." + skill + ".summary", Resources.Font.UI, 146, 2);
        }
        for (String role : List.of("knight", "brute", "assassin", "ranger", "mage", "warlock")) {
            fits(problems, texts, language, "champions.menu.class." + role + ".tag.1", Resources.Font.UI, 62, 1);
            fits(problems, texts, language, "champions.menu.class." + role + ".tag.2", Resources.Font.UI, 62, 2);
        }
        for (String slot : List.of("sword", "axe", "bow", "passive_a", "passive_b", "global")) {
            fits(problems, texts, language, "champions.menu.pick." + slot, Resources.Font.UI_LARGE, 264, 1);
            fits(problems, texts, language, "champions.menu.editor.slot." + slot, Resources.Font.UI, 120, 1);
        }
        fits(problems, texts, language, "champions.menu.classes.choose", Resources.Font.UI_LARGE, 340, 1);
        fits(problems, texts, language, "champions.menu.classes.title", Resources.Font.UI, 60, 1);
        fits(problems, texts, language, "champions.menu.screen.back", Resources.Font.UI, 48, 1);
        fits(problems, texts, language, "champions.menu.pick.step", Resources.Font.UI, 46, 1);
        fits(problems, texts, language, "champions.menu.editor.rename", Resources.Font.UI, 46, 1);
        fits(problems, texts, language, "champions.menu.editor.slot.empty", Resources.Font.UI, 78, 1);
        fits(problems, texts, language, "champions.menu.class.equip", Resources.Font.UI, 80, 1);
        fits(problems, texts, language, "champions.menu.rename.title", Resources.Font.UI_LARGE, 280, 1);
        fits(problems, texts, language, "champions.menu.rename.hint", Resources.Font.UI, 280, 2);
        fits(problems, texts, language, "champions.menu.rename.error", Resources.Font.UI, 280, 3);

        assertEquals(List.of(), problems);
    }

    private static void fits(List<String> problems, Properties texts, String language, String key, Key font, int width, int lines) {
        final String text = texts.getProperty(key);
        if (text == null || text.isBlank()) {
            problems.add(key + " is missing");
            return;
        }
        final Component shown = Component.text(MessageFormat.format(text, 6, 6)).font(font);
        final List<Component> wrapped = TextWrap.lines(shown, width, 0, Locale.of(language));
        // A single word wider than the place is cut, which leaves an ellipsis.
        if (wrapped.size() > lines || wrapped.toString().contains("...")) {
            problems.add(key + " takes " + wrapped.size() + " lines of " + width + " px: " + text);
        }
    }

    private static Properties texts(String language) throws IOException {
        final Properties texts = new Properties();
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve("translations/champions_" + language + ".properties"))) {
            texts.load(reader);
        }
        return texts;
    }

    private static GuiScreens screens() throws IOException {
        final GuiScreens screens = new GuiScreens(new GuiRegistry(), new DialogSessions(null, null, null));
        screens.load("core", GuiScreens.class);
        screens.load("champions", files());
        return screens;
    }

    private static Map<String, String> files() throws IOException {
        final Map<String, String> files = new HashMap<>();
        for (String folder : List.of("gui", "translations")) {
            try (Stream<Path> paths = Files.walk(RESOURCES.resolve(folder))) {
                for (Path path : paths.filter(Files::isRegularFile).toList()) {
                    files.put(RESOURCES.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                }
            }
        }
        return files;
    }
}
