package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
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
}
