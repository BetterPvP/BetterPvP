package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.BinaryTagTypes;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.nbt.StringBinaryTag;

/**
 * Takes everything that runs commands out of the game's data: command blocks as blocks, items and in minecarts, and
 * clicks on text, such as a sign's. It goes by what the data looks like, so it works in any file and at any depth.
 */
@UtilityClass
class CommandCleaner {

    /** What a click may do. Everything else can run a command, a dialog included. */
    private static final Set<String> HARMLESS_CLICKS = Set.of("open_url", "copy_to_clipboard", "suggest_command", "change_page");
    /** The last two are what Minecraft 1.10 and older called them. */
    private static final Set<String> COMMANDS = Set.of("command_block", "chain_command_block", "repeating_command_block",
            "command_block_minecart", "commandblock_minecart", "control", "minecartcommandblock");
    private static final Set<String> IDS = Set.of("id", "Id");
    /** What an entry of a list holds, such as a slot of a shulker box. The game can't read one without it. */
    private static final Set<String> HELD = Set.of("item", "entity");
    /** The second one is from before Minecraft 1.21.5. */
    private static final Set<String> CLICKS = Set.of("click_event", "clickEvent");

    /** Whether a block, item or entity runs commands. A block can come with its state, as in {@code command_block[facing=up]}. */
    static boolean isCommand(String id) {
        final String name = id.toLowerCase(Locale.ROOT).replaceFirst("^minecraft:", "");
        final int state = name.indexOf('[');
        return COMMANDS.contains(state < 0 ? name : name.substring(0, state));
    }

    static CompoundBinaryTag clean(CompoundBinaryTag tag) {
        if (isCommand(tag.getString("Name"))) {
            return CompoundBinaryTag.builder().putString("Name", "minecraft:air").build();
        }
        final CompoundBinaryTag.Builder cleaned = CompoundBinaryTag.builder(tag.size());
        for (Map.Entry<String, ? extends BinaryTag> entry : tag) {
            if (!CLICKS.contains(entry.getKey()) || isHarmless(entry.getValue())) {
                cleanValue(entry.getValue()).ifPresent(value -> cleaned.put(entry.getKey(), value));
            }
        }
        return cleaned.build();
    }

    /** Empty when the value itself has to go. */
    private static Optional<BinaryTag> cleanValue(BinaryTag tag) {
        return switch (tag) {
            case CompoundBinaryTag compound when isCommand(compound) -> Optional.empty();
            case CompoundBinaryTag compound -> Optional.of(clean(compound));
            case ListBinaryTag list when list.elementType() == BinaryTagTypes.COMPOUND || list.elementType() == BinaryTagTypes.LIST
                    || list.elementType() == BinaryTagTypes.STRING ->
                    Optional.of(ListBinaryTag.from(list.stream().filter(element -> !holdsCommand(element))
                            .flatMap(element -> cleanValue(element).stream()).toList()));
            case StringBinaryTag string -> Optional.of(cleanText(string));
            default -> Optional.of(tag);
        };
    }

    private static boolean isCommand(CompoundBinaryTag tag) {
        return IDS.stream().anyMatch(id -> isCommand(tag.getString(id)));
    }

    private static boolean holdsCommand(BinaryTag element) {
        return element instanceof CompoundBinaryTag compound && HELD.stream().anyMatch(held -> isCommand(compound.getCompound(held)));
    }

    private static boolean isHarmless(BinaryTag click) {
        return click instanceof CompoundBinaryTag compound && HARMLESS_CLICKS.contains(compound.getString("action"));
    }

    /** Before Minecraft 1.21.5 text was JSON in a string. */
    private static StringBinaryTag cleanText(StringBinaryTag tag) {
        final String text = tag.value();
        // A backslash can hide the word
        if (CLICKS.stream().noneMatch(text::contains) && !text.contains("\\u")) {
            return tag;
        }
        try {
            final JsonElement json = JsonParser.parseString(text);
            return removeClicks(json) ? StringBinaryTag.stringBinaryTag(json.toString()) : tag;
        } catch (JsonParseException notText) {
            return tag;
        }
    }

    private static boolean isHarmless(JsonElement click) {
        return click instanceof JsonObject event && event.get("action") instanceof JsonPrimitive action
                && HARMLESS_CLICKS.contains(action.getAsString());
    }

    private static boolean removeClicks(JsonElement json) {
        boolean removed = false;
        if (json instanceof JsonObject object) {
            for (String click : CLICKS) {
                if (object.has(click) && !isHarmless(object.get(click))) {
                    object.remove(click);
                    removed = true;
                }
            }
        }
        final Stream<JsonElement> inside = json.isJsonObject() ? json.getAsJsonObject().asMap().values().stream()
                : json.isJsonArray() ? json.getAsJsonArray().asList().stream() : Stream.empty();
        for (JsonElement element : inside.toList()) {
            removed |= removeClicks(element);
        }
        return removed;
    }
}
