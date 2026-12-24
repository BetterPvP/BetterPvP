package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looks as the shipped settlers.yml gives them. */
class CampSettlerNumbersTest {

    @Test
    void ac43_eachLookLayersOverTheDefault() {
        final SettlerConfig config = ShippedSettlers.config();
        final SettlerLook builder = config.look(CampProfessions.BUILDER, SettlerRarity.COMMON);
        assertEquals("scene_market_1", builder.getModel());
        assertEquals("settler_builder", builder.getSkin());
        assertEquals("scene_blacksmith_1:idle", builder.getWorkAnimation());
        assertEquals("vendor_stand_2", builder.getIdleAnimation(), "from the default");

        assertEquals("settler_farmer", config.look(CampProfessions.FARMER, SettlerRarity.RARE).getSkin());
        assertEquals("settler_wanderer", config.look(null, SettlerRarity.LEGENDARY).getSkin());
        assertEquals("settler_steward", config.look("steward").getSkin());
        assertEquals("scene_market_1", config.look("steward").getModel());
        assertEquals("skin_farmer", config.defaultLook().getSkin());
    }

    @Test
    void ac43_aRarityLookOverridesItsProfessions() {
        final SettlerConfig config = ShippedSettlers.config(yaml -> {
            yaml.set("looks.builder.rarities.legendary.skin", "settler_builder_gold");
            yaml.set("looks.builder.rarities.legendary.size", 1.1);
        });
        final SettlerLook legendary = config.look(CampProfessions.BUILDER, SettlerRarity.LEGENDARY);
        assertEquals("settler_builder_gold", legendary.getSkin());
        assertEquals(1.1, legendary.getSize(), 1e-9);
        assertEquals("scene_blacksmith_1:idle", legendary.getWorkAnimation(), "the profession's still shows through");
        assertEquals("settler_builder", config.look(CampProfessions.BUILDER, SettlerRarity.RARE).getSkin());
        assertTrue(Arrays.stream(SettlerRarity.values()).allMatch(rarity ->
                config.look(CampProfessions.FARMER, rarity).getSkin().equals("settler_farmer")));
    }
}
