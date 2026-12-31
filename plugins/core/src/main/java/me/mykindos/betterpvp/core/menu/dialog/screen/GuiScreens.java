package me.mykindos.betterpvp.core.menu.dialog.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.DialogClick;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.jar.JarEntry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Loads screens and opens them for players. Each player has a stack of open screens, so {@code open} actions stack
 * and {@code back} returns. See {@code docs/core-gui-screens.md}.
 */
@Singleton
@CustomLog
public class GuiScreens implements Listener {

    /** The files the pack generator reads too: screens, components and asset files, no subfolders. */
    private static final Pattern SCREEN_FILE = Pattern.compile("gui/[^/]+\\.json");
    private static final Pattern COMPONENT_FILE = Pattern.compile("gui/components/[^/]+\\.json");
    private static final Pattern ASSET_FILE = Pattern.compile("gui/assets/[^/]+\\.json");
    private static final Pattern TRANSLATION_FILE = Pattern.compile("translations/[^/]+_([a-z]+)\\.properties");
    private static final String DEFAULT_LANGUAGE = "en";

    private final GuiRegistry registry;
    private final DialogSessions sessions;
    private final Map<String, ScreenDefinition> screens = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> declared = new ConcurrentHashMap<>();
    private final Map<String, AssetTable> tables = new ConcurrentHashMap<>();
    /** Each namespace's translations by language, which auto width buttons are sized by. */
    private final Map<String, Map<String, Map<String, String>>> translations = new ConcurrentHashMap<>();
    /** Screens whose auto width buttons resolve differently per language: key, then language. */
    private final Map<String, Map<String, ScreenDefinition>> localized = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Frame>> stacks = new ConcurrentHashMap<>();

    @Inject
    public GuiScreens(GuiRegistry registry, DialogSessions sessions) {
        this.registry = registry;
        this.sessions = sessions;
    }

    /**
     * Loads a namespace's files: screens ({@code gui/*.json}), components ({@code gui/components/*.json}) and asset
     * files ({@code gui/assets/*.json}), given as file name to content. Call {@link #validate()} once every plugin has
     * registered its extensions.
     */
    public void load(String namespace, Map<String, String> files) {
        final Set<String> assets = new HashSet<>();
        translations.put(namespace, translationTables(files));
        final Set<String> languages = new TreeSet<>(translations.get(namespace).keySet());
        languages.addAll(translations.getOrDefault("core", Map.of()).keySet());
        languages.add(DEFAULT_LANGUAGE);
        final AutoWidths widths = widths(namespace, DEFAULT_LANGUAGE);
        files.forEach((path, json) -> {
            if (COMPONENT_FILE.matcher(path).matches()) {
                guard(path, () -> ScreenParser.components(namespace, path, resolve(widths, json))
                        .forEach((name, component) -> registry.component(namespace, name, component)));
            }
        });
        files.forEach((path, json) -> {
            if (ASSET_FILE.matcher(path).matches()) {
                guard(path, () -> assets.addAll(ScreenAssets.collect(ScreenParser.assets(namespace, path, resolve(widths, json)), this::component)));
            } else if (SCREEN_FILE.matcher(path).matches()) {
                guard(path, () -> {
                    final ScreenDefinition screen = ScreenParser.screen(namespace, path, resolve(widths, json));
                    assets.addAll(ScreenAssets.collect(screen, this::component));
                    screens.put(screen.key(), screen);
                    if (json.contains("\"auto\"")) {
                        final Map<String, ScreenDefinition> variants = new HashMap<>();
                        for (String language : languages) {
                            final ScreenDefinition variant = ScreenParser.screen(namespace, path, resolve(widths(namespace, language), json));
                            assets.addAll(ScreenAssets.collect(variant, this::component));
                            variants.put(language, variant);
                        }
                        localized.put(screen.key(), variants);
                    }
                });
            }
        });
        declared.put(namespace, assets);
        tables.put(namespace, new AssetTable(namespace, assets));
    }

    private static String resolve(AutoWidths widths, String json) {
        final JsonElement tree = JsonParser.parseString(json);
        widths.resolve(tree);
        return tree.toString();
    }

    private AutoWidths widths(String namespace, String language) {
        final Map<String, Map<String, String>> own = translations.getOrDefault(namespace, Map.of());
        final Map<String, Map<String, String>> core = translations.getOrDefault("core", Map.of());
        final List<Map<String, String>> tables = new ArrayList<>();
        for (String lookup : List.of(language, DEFAULT_LANGUAGE)) {
            tables.add(own.getOrDefault(lookup, Map.of()));
            tables.add(core.getOrDefault(lookup, Map.of()));
        }
        return new AutoWidths(tables);
    }

    /** The screen as drawn for this player's language, which differs when auto width buttons size to its text. */
    private ScreenDefinition forPlayer(ScreenDefinition screen, Player player) {
        final Map<String, ScreenDefinition> variants = localized.get(screen.key());
        return variants == null ? screen : variants.getOrDefault(player.locale().getLanguage(), screen);
    }

    private static Map<String, Map<String, String>> translationTables(Map<String, String> files) {
        final Map<String, Map<String, String>> tables = new HashMap<>();
        files.forEach((path, content) -> {
            final Matcher matcher = TRANSLATION_FILE.matcher(path);
            if (matcher.matches()) {
                final Properties properties = new Properties();
                try {
                    properties.load(new StringReader(content));
                } catch (IOException e) {
                    throw new IllegalStateException("Could not read " + path, e);
                }
                final Map<String, String> table = new HashMap<>();
                properties.forEach((key, value) -> table.put(key.toString(), value.toString()));
                tables.put(matcher.group(1), table);
            }
        });
        return tables;
    }

    /** A broken file is logged and skipped, so one typo never stops the plugin from enabling. */
    private void guard(String path, Runnable load) {
        try {
            load.run();
        } catch (RuntimeException e) {
            log.error("Could not load GUI file {}: {}", path, e.getMessage()).submit();
        }
    }

    /** Loads every {@code gui/} file packaged with a plugin, under a namespace. */
    public void load(String namespace, Class<?> owner) {
        final Map<String, String> files = new LinkedHashMap<>();
        try {
            final URI location = owner.getProtectionDomain().getCodeSource().getLocation().toURI();
            final Path root = Path.of(location);
            if (Files.isDirectory(root)) {
                // Run from a build folder, where classes and resources sit in separate directories.
                for (String resource : List.of("gui", "translations")) {
                    final URL folder = owner.getClassLoader().getResource(resource);
                    if (folder == null) {
                        continue;
                    }
                    final Path base = Path.of(folder.toURI());
                    try (Stream<Path> paths = Files.walk(base)) {
                        for (Path path : paths.filter(path -> path.toString().endsWith(".json")
                                || path.toString().endsWith(".properties")).toList()) {
                            files.put(resource + "/" + base.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                        }
                    }
                }
            } else {
                try (JarFile jar = new JarFile(root.toFile())) {
                    for (JarEntry entry : Collections.list(jar.entries())) {
                        if ((entry.getName().startsWith("gui/") && entry.getName().endsWith(".json"))
                                || (entry.getName().startsWith("translations/") && entry.getName().endsWith(".properties"))) {
                            try (InputStream input = jar.getInputStream(entry)) {
                                files.put(entry.getName(), new String(input.readAllBytes(), StandardCharsets.UTF_8));
                            }
                        }
                    }
                }
            }
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("Could not read the gui files of " + namespace, e);
        }
        load(namespace, files);
    }

    /** Adds a screen built in code. Its art must already be declared by the namespace's files. */
    public void register(ScreenDefinition screen) {
        screens.put(screen.key(), screen);
    }

    /**
     * Whether a namespace's files declare a sprite at a size, so a screen can draw it by a bound name. Lets code fall
     * back to another sprite when, for example, a skill has no icon in the pack yet.
     */
    public boolean hasSprite(String namespace, String sprite, int width, int height) {
        return declared.getOrDefault(namespace, Set.of()).contains(ScreenAssets.sprite(sprite, width, height, 0, 0, false));
    }

    @Nullable
    public ScreenDefinition definition(String key) {
        return screens.get(key);
    }

    /** Problems with every loaded screen, each naming the screen. Empty when all are valid. */
    public List<String> validate() {
        final List<String> problems = new ArrayList<>();
        for (ScreenDefinition screen : screens.values()) {
            for (String problem : validate(screen)) {
                problems.add(screen.key() + ": " + problem);
            }
        }
        localized.forEach((key, variants) -> variants.forEach((language, screen) -> {
            for (String problem : validate(screen)) {
                problems.add(key + " (" + language + "): " + problem);
            }
        }));
        return problems;
    }

    /** Problems with one screen: art the pack will not have, unknown components, element types or actions. */
    public List<String> validate(ScreenDefinition screen) {
        final List<String> problems = new ArrayList<>();
        final Set<String> assets;
        try {
            assets = ScreenAssets.collect(screen, this::component);
        } catch (IllegalArgumentException e) {
            return List.of(e.getMessage());
        }
        final Set<String> available = declared.getOrDefault(screen.getNamespace(), Set.of());
        assets.stream().filter(asset -> !available.contains(asset)).sorted()
                .forEach(asset -> problems.add("art " + asset + " is not declared in a screen, component or asset file"));
        for (String asset : assets) {
            if (ScreenAssets.height(asset) > ScreenAssets.MAX_GLYPH) {
                problems.add("art " + asset + " is taller than " + ScreenAssets.MAX_GLYPH + " px");
            }
            if ((asset.startsWith("hover:") || asset.startsWith("anim:")) && ScreenAssets.width(asset) > ScreenAssets.MAX_GLYPH - 2) {
                problems.add("art " + asset + " is wider than " + (ScreenAssets.MAX_GLYPH - 2) + " px");
            }
            if (asset.startsWith("anim:") && ScreenAssets.height(asset) * Integer.parseInt(asset.split(":")[3]) > ScreenAssets.MAX_GLYPH) {
                problems.add("art " + asset + " is a frame strip taller than " + ScreenAssets.MAX_GLYPH + " px");
            }
        }
        if (!screen.getBackdrop().isEmpty() && screen.getCanvasHeight() > ScreenAssets.BACKDROP_MAX_HEIGHT) {
            problems.add("the canvas is " + screen.getCanvasHeight() + " px tall with a backdrop, which only lines up up to "
                    + ScreenAssets.BACKDROP_MAX_HEIGHT + " px. Draw the art as box elements in the canvas instead");
        }
        new Checker(screen, problems).walk(screen.getElements());
        return problems;
    }

    public void open(Player player, String key, Map<String, Object> state, Map<String, ActionHandler> bindings) {
        final ScreenDefinition screen = screens.get(key);
        if (screen == null) {
            throw new IllegalArgumentException("No screen " + key);
        }
        open(player, forPlayer(screen, player), state, bindings);
    }

    /** Opens a screen, replacing whatever screens the player has open. */
    public void open(Player player, ScreenDefinition screen, Map<String, Object> state, Map<String, ActionHandler> bindings) {
        final Deque<Frame> stack = new ArrayDeque<>();
        stack.push(frame(screen, state, bindings));
        stacks.put(player.getUniqueId(), stack);
        playSound(player, screen, "open");
        render(player);
    }

    public void close(Player player) {
        final Deque<Frame> stack = stacks.remove(player.getUniqueId());
        if (stack != null && !stack.isEmpty()) {
            playSound(player, stack.peek().screen, "close");
        }
        sessions.close(player);
    }

    /** The state of the screen the player sees, or null. */
    @Nullable
    public ScreenState state(Player player) {
        final Deque<Frame> stack = stacks.get(player.getUniqueId());
        return stack == null || stack.isEmpty() ? null : stack.peek().state;
    }

    /** Re-renders the player's screen, after Java changed its state from outside an action. */
    public void refresh(Player player) {
        if (stacks.containsKey(player.getUniqueId())) {
            render(player);
        }
    }

    /** Every plugin has registered its extensions by now, so named actions, styles and types can be checked. */
    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        validate().forEach(problem -> log.error("GUI screen problem: {}", problem).submit());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stacks.remove(event.getPlayer().getUniqueId());
    }

    private Frame frame(ScreenDefinition screen, Map<String, Object> state, Map<String, ActionHandler> bindings) {
        final Map<String, Object> values = new LinkedHashMap<>(screen.getState());
        values.putAll(state);
        return new Frame(screen, new ScreenState(values), Map.copyOf(bindings));
    }

    private void render(Player player) {
        final Frame frame = stacks.get(player.getUniqueId()).peek();
        final AssetTable table = tables.computeIfAbsent(frame.screen.getNamespace(), namespace -> new AssetTable(namespace, Set.of()));
        sessions.open(player, ScreenRenderer.render(player, frame.screen, frame.state, registry, table,
                (action, scope) -> click(frame, action, scope)));
    }

    private DialogClick click(Frame frame, ActionSpec action, Function<String, Object> scope) {
        return (player, inputs) -> {
            final Deque<Frame> stack = stacks.get(player.getUniqueId());
            if (stack == null || stack.peek() != frame) {
                return;
            }
            inputs.asMap().forEach(frame.state::set);
            frame.state.set("error", null);
            final ActionResult result = run(player, frame, action, scope);
            apply(player, frame, result);
            // An error and a menu that opened or closed have a sound of their own
            if (result.getKind() != ActionResult.Kind.ERROR && stacks.get(player.getUniqueId()) == stack) {
                playSound(player, frame.screen, "click");
            }
        };
    }

    /** Runs an action. Built-ins become results directly, named actions call their handler. */
    private ActionResult run(Player player, Frame frame, ActionSpec action, Function<String, Object> scope) {
        return switch (action) {
            case ActionSpec.Call call -> {
                ActionHandler handler = frame.bindings.get(call.getName());
                if (handler == null) {
                    handler = registry.action(frame.screen.getNamespace(), call.getName());
                }
                if (handler == null) {
                    throw new IllegalStateException(frame.screen.key() + " calls " + call.getName() + ", which is neither bound nor registered");
                }
                final Map<String, Object> args = new HashMap<>();
                call.getArgs().forEach((name, template) -> args.put(name, evaluate(template, scope)));
                yield handler.handle(new ActionHandler.Context(player, frame.state, args));
            }
            case ActionSpec.Set set -> {
                set.getValues().forEach((key, template) -> frame.state.set(key, evaluate(template, scope)));
                yield ActionResult.update();
            }
            case ActionSpec.Open open -> {
                final Map<String, Object> state = new HashMap<>();
                open.getState().forEach((key, template) -> state.put(key, evaluate(template, scope)));
                yield ActionResult.open(open.getScreen(), state);
            }
            case ActionSpec.Back back -> ActionResult.back();
            case ActionSpec.Close close -> ActionResult.close();
            case ActionSpec.Sound sound -> {
                player.playSound(Sound.sound(Key.key(sound.getSound()), Sound.Source.MASTER, 1f, 1f));
                yield ActionResult.none();
            }
            case ActionSpec.Sequence sequence -> {
                ActionResult result = ActionResult.none();
                for (ActionSpec step : sequence.getActions()) {
                    result = run(player, frame, step, scope);
                    if (result.getKind() == ActionResult.Kind.OPEN || result.getKind() == ActionResult.Kind.BACK
                            || result.getKind() == ActionResult.Kind.CLOSE || result.getKind() == ActionResult.Kind.ERROR) {
                        yield result;
                    }
                    // Applied here so the next step sees it. The sequence then re-renders once.
                    if (result.getKind() == ActionResult.Kind.UPDATE && result.getChange() != null) {
                        result.getChange().accept(frame.state);
                    }
                }
                yield ActionResult.update();
            }
        };
    }

    private void apply(Player player, Frame frame, ActionResult result) {
        final Deque<Frame> stack = stacks.get(player.getUniqueId());
        switch (result.getKind()) {
            case NONE -> {
            }
            case UPDATE -> {
                if (result.getChange() != null) {
                    result.getChange().accept(frame.state);
                }
                render(player);
            }
            case ERROR -> {
                frame.state.set("error", Translations.render(Translations.component(result.getErrorKey()), player.locale()));
                playSound(player, frame.screen, "error");
                render(player);
            }
            case OPEN -> {
                final String key = result.getScreen().contains(":") ? result.getScreen() : frame.screen.getNamespace() + ":" + result.getScreen();
                final ScreenDefinition next = screens.get(key);
                if (next == null) {
                    throw new IllegalStateException(frame.screen.key() + " opens " + key + ", which is not loaded");
                }
                stack.push(frame(forPlayer(next, player), result.getState(), frame.bindings));
                render(player);
            }
            case BACK -> {
                stack.pop();
                if (stack.isEmpty()) {
                    close(player);
                } else {
                    render(player);
                }
            }
            case CLOSE -> close(player);
        }
    }

    private Object evaluate(String template, Function<String, Object> scope) {
        return Expressions.evaluate(template, scope, registry.formatters());
    }

    private void playSound(Player player, ScreenDefinition screen, String event) {
        final String sound = screen.getSounds().containsKey(event) ? screen.getSounds().get(event)
                : registry.sound(screen.getNamespace(), event);
        if (sound != null) {
            player.playSound(Sound.sound(Key.key(sound), Sound.Source.MASTER, 1f, 1f));
        }
    }

    private ScreenDefinition.Component component(ScreenDefinition screen, String name) {
        final ScreenDefinition.Component own = screen.getComponents().get(name);
        return own != null ? own : registry.component(screen.getNamespace(), name);
    }

    private static final class Frame {
        private final ScreenDefinition screen;
        private final ScreenState state;
        private final Map<String, ActionHandler> bindings;

        private Frame(ScreenDefinition screen, ScreenState state, Map<String, ActionHandler> bindings) {
            this.screen = screen;
            this.state = state;
            this.bindings = bindings;
        }
    }

    /** Checks the names a screen refers to: actions, element types and text styles. */
    private final class Checker {
        private final ScreenDefinition screen;
        private final List<String> problems;

        private Checker(ScreenDefinition screen, List<String> problems) {
            this.screen = screen;
            this.problems = problems;
        }

        void walk(List<Node> nodes) {
            nodes.forEach(this::walk);
        }

        private void walk(Node node) {
            switch (node) {
                case Node.Text text -> {
                    style(text.getStyle());
                    action(text.getOnClick());
                }
                case Node.Box box -> {
                }
                case Node.Button button -> {
                    style(button.getLabelStyle());
                    if (button.getSelectedLabelStyle() != null) {
                        style(button.getSelectedLabelStyle());
                    }
                    action(button.getOnClick());
                    if (button.getWidth() > ScreenAssets.MAX_GLYPH) {
                        problems.add("button " + button.getStyle() + " is wider than " + ScreenAssets.MAX_GLYPH + " px");
                    }
                }
                case Node.Icon icon -> action(icon.getOnClick());
                case Node.Group group -> walk(group.getChildren());
                case Node.Repeat repeat -> walk(repeat.getChildren());
                case Node.Switch choice -> {
                    choice.getCases().values().forEach(this::walk);
                    walk(choice.getFallback());
                }
                case Node.When when -> {
                    walk(when.getThen());
                    walk(when.getOtherwise());
                }
                case Node.Use use -> {
                    action(use.getOutside());
                    final ScreenDefinition.Component component = component(screen, use.getComponent());
                    if (component != null) {
                        walk(component.getElements());
                    }
                }
                case Node.Custom custom -> {
                    final ElementType type = registry.elementType(screen.getNamespace(), custom.getType());
                    if (type == null) {
                        problems.add("element type " + custom.getType() + " is not registered");
                    } else {
                        type.validate(custom).forEach(problem -> problems.add(custom.getType() + ": " + problem));
                    }
                }
            }
        }

        private void style(String name) {
            if (registry.textStyle(screen.getNamespace(), name) == null) {
                problems.add("text style " + name + " is not registered");
            }
        }

        private void action(@Nullable ActionSpec action) {
            switch (action) {
                case null -> {
                }
                case ActionSpec.Call call -> {
                    if (!screen.getActions().contains(call.getName()) && registry.action(screen.getNamespace(), call.getName()) == null) {
                        problems.add("action " + call.getName() + " is neither listed in \"actions\" nor registered");
                    }
                }
                case ActionSpec.Sequence sequence -> sequence.getActions().forEach(this::action);
                default -> {
                }
            }
        }
    }
}
