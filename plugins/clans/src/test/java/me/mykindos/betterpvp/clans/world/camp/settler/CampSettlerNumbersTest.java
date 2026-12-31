package me.mykindos.betterpvp.clans.world.camp.settler;

import com.google.gson.JsonParser;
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
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looks as the shipped settlers.yml gives them. */
class CampSettlerNumbersTest {

    @Test
    void ac43_eachLookLayersOverTheDefault() {
        final SettlerConfig config = ShippedSettlers.config();
        final SettlerLook builder = config.look(SettlerKind.WORKER, SettlerRarity.COMMON);
        assertEquals("scene_market_1", builder.getModel());
        assertEquals("settler_builder", builder.getSkin());
        assertEquals("scene_blacksmith_1:idle", builder.getWorkAnimation());
        assertEquals("vendor_stand_2", builder.getIdleAnimation(), "from the default");

        assertEquals("settler_wanderer", config.look(SettlerKind.RESIDENT, SettlerRarity.LEGENDARY).getSkin());
        assertEquals("settler_steward", config.look("steward").getSkin());
        assertEquals("scene_market_1", config.look("steward").getModel());
        assertEquals("skin_farmer", config.defaultLook().getSkin());
    }

    @Test
    void ac43_aRarityLookOverridesItsKinds() {
        final SettlerConfig config = ShippedSettlers.config(yaml -> {
            yaml.set("looks.worker.rarities.legendary.skin", "settler_builder_gold");
            yaml.set("looks.worker.rarities.legendary.size", 1.1);
        });
        final SettlerLook legendary = config.look(SettlerKind.WORKER, SettlerRarity.LEGENDARY);
        assertEquals("settler_builder_gold", legendary.getSkin());
        assertEquals(1.1, legendary.getSize(), 1e-9);
        assertEquals("scene_blacksmith_1:idle", legendary.getWorkAnimation(), "the kind's still shows through");
        assertEquals("settler_builder", config.look(SettlerKind.WORKER, SettlerRarity.RARE).getSkin());
        assertTrue(Arrays.stream(SettlerRarity.values()).allMatch(rarity ->
                config.look(SettlerKind.RESIDENT, rarity).getSkin().equals("settler_wanderer")));
    }

    @Test
    void onlyWorkersHaveToolsAndTheClipOfEachShips() throws IOException {
        final SettlerConfig config = ShippedSettlers.config();
        final List<SettlerTool> tools = config.look(SettlerKind.WORKER, SettlerRarity.LEGENDARY).getTools();
        assertEquals(List.of("item/tool/hammer", "item/tool/handsaw", "item/tool/brush", "item/tool/shovel"),
                tools.stream().map(tool -> tool.getItem().getKey()).toList());
        assertEquals(List.of(), config.look(SettlerKind.RESIDENT, SettlerRarity.COMMON).getTools());
        assertEquals(List.of(), config.look("steward").getTools());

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
                config.look(SettlerKind.WORKER, SettlerRarity.COMMON).getTools());
    }
}
