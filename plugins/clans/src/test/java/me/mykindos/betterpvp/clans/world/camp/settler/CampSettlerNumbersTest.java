package me.mykindos.betterpvp.clans.world.camp.settler;

import com.google.gson.JsonParser;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerTool;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looks as the shipped settlers.yml gives them. */
class CampSettlerNumbersTest {

    @Test
    void ac43_eachLookLayersOverTheDefault() {
        final SettlerConfig config = ShippedSettlers.config();
        final SettlerLook builder = config.look(settler(1, SettlerKind.WORKER, SettlerRarity.COMMON));
        assertEquals("scene_market_1", builder.getModel());
        assertEquals("scene_blacksmith_1:idle", builder.getWorkAnimation());
        assertEquals("vendor_stand_2", builder.getIdleAnimation(), "from the default");
        assertEquals("scene_market_1", config.look("steward", "1").getModel());
        assertEquals("skin_farmer", config.defaultLook().getSkin());
    }

    @Test
    void ac43_aRarityLookOverridesItsKinds() {
        final SettlerConfig config = ShippedSettlers.config(yaml -> {
            yaml.set("looks.worker.rarities.legendary.skin", "settler_builder_gold");
            yaml.set("looks.worker.rarities.legendary.size", 1.1);
        });
        final SettlerLook legendary = config.look(settler(1, SettlerKind.WORKER, SettlerRarity.LEGENDARY));
        assertEquals("settler_builder_gold", legendary.getSkin());
        assertEquals(1.1, legendary.getSize(), 1e-9);
        assertEquals("scene_blacksmith_1:idle", legendary.getWorkAnimation(), "the kind's still shows through");
        assertTrue(config.look(settler(1, SettlerKind.WORKER, SettlerRarity.RARE)).getSkin().startsWith("skin_builder_"));
    }

    @Test
    void everySkinOfAListIsWornAndASettlerKeepsItsOwn() {
        final Map<String, Set<String>> skins = new HashMap<>();
        final SettlerConfig config = ShippedSettlers.config(yaml -> List.of("worker", "resident", "steward").forEach(look ->
                skins.put(look, Set.copyOf(yaml.getStringList("looks." + look + ".skin")))));
        assertTrue(skins.get("worker").size() > 1);
        assertEquals(skins.get("worker"), worn(id -> config.look(settler(id, SettlerKind.WORKER, SettlerRarity.COMMON))));
        assertEquals(skins.get("resident"), worn(id -> config.look(settler(id, SettlerKind.RESIDENT, SettlerRarity.COMMON))));
        assertEquals(skins.get("steward"), worn(id -> config.look("steward", String.valueOf(id))));

        final SettlerConfig restarted = ShippedSettlers.config();
        for (int id = 0; id < 100; id++) {
            final Settler settler = settler(id, SettlerKind.RESIDENT, SettlerRarity.COMMON);
            assertEquals(config.look(settler), restarted.look(settler));
        }
    }

    @Test
    void aNewSkinOnlyChangesTheSettlersWhoGetIt() {
        final SettlerConfig before = ShippedSettlers.config();
        final SettlerConfig after = ShippedSettlers.config(yaml -> {
            final List<String> skins = new ArrayList<>(yaml.getStringList("looks.worker.skin"));
            skins.addFirst("skin_builder_new");
            yaml.set("looks.worker.skin", skins);
        });
        int changed = 0;
        for (int id = 0; id < 500; id++) {
            final Settler settler = settler(id, SettlerKind.WORKER, SettlerRarity.COMMON);
            final String skin = after.look(settler).getSkin();
            if (skin.equals("skin_builder_new")) {
                changed++;
            } else {
                assertEquals(before.look(settler).getSkin(), skin);
            }
        }
        assertTrue(changed > 20 && changed < 120, changed + " of 500 changed, about 63 are expected");
    }

    private static Set<String> worn(Function<Integer, SettlerLook> look) {
        return IntStream.range(0, 1_000).boxed().map(look).map(SettlerLook::getSkin).collect(Collectors.toSet());
    }

    private static Settler settler(int id, SettlerKind kind, SettlerRarity rarity) {
        final Settler settler = new Settler();
        settler.setId(new UUID(0, id));
        settler.setKind(kind);
        settler.setRarity(rarity);
        return settler;
    }

    @Test
    void onlyWorkersHaveToolsAndTheClipOfEachShips() throws IOException {
        final SettlerConfig config = ShippedSettlers.config();
        final List<SettlerTool> tools = config.look(settler(1, SettlerKind.WORKER, SettlerRarity.LEGENDARY)).getTools();
        assertEquals(List.of("item/tool/hammer", "item/tool/handsaw", "item/tool/brush", "item/tool/shovel"),
                tools.stream().map(tool -> tool.getItem().getKey()).toList());
        assertEquals(List.of(), config.look(settler(1, SettlerKind.RESIDENT, SettlerRarity.COMMON)).getTools());
        assertEquals(List.of(), config.look("steward", "1").getTools());

        try (InputStream file = SettlerLook.class.getResourceAsStream("/models/constructor_tools.bbmodel")) {
            final Set<String> clips = new HashSet<>();
            JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("animations")
                    .forEach(clip -> {
                        // Without a size of its own the tool stays in the pocket
                        if (clip.toString().contains("\"channel\":\"scale\"")) {
                            clips.add("constructor_tools:" + clip.getAsJsonObject().get("name").getAsString());
                        }
                    });
            tools.forEach(tool -> assertTrue(clips.contains(tool.getWorkAnimation()), tool.getWorkAnimation()));
        }
    }

    @Test
    void aToolWithoutAnItemOrAClipIsLeftOut() {
        final SettlerConfig config = ShippedSettlers.config(yaml -> yaml.set("looks.worker.tools", List.of(
                Map.of("item", "betterpvp:item/tool/hammer"),
                Map.of("work", "constructor_tools:saw"),
                Map.of("item", "minecraft:iron_axe", "work", "constructor_tools:hammer"))));
        assertEquals(List.of(new SettlerTool(NamespacedKey.minecraft("iron_axe"), "constructor_tools:hammer")),
                config.look(settler(1, SettlerKind.WORKER, SettlerRarity.COMMON)).getTools());
    }
}
