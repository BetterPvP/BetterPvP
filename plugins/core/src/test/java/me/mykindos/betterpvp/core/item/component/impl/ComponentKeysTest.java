package me.mykindos.betterpvp.core.item.component.impl;

import io.papermc.paper.plugin.configuration.PluginMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Component keys stay what items were saved with")
class ComponentKeysTest {

    private static final String CORE = "me.mykindos.betterpvp.core.";

    @ParameterizedTest(name = "{0}")
    @DisplayName("each key is the one the Core plugin's name used to give it")
    @CsvSource({
            "interaction.component.InteractionContainerComponent, interactions",
            "item.component.impl.fuel.FuelComponent, fuel",
            "item.component.impl.socketables.gems.diamond.DiamondGem, flawless_diamond",
            "item.component.impl.socketables.gems.emerald.EmeraldGem, flawless_emerald",
            "item.component.impl.socketables.gems.ruby.RubyGem, flawless_ruby",
            "item.component.impl.socketables.gems.sapphire.SapphireGem, flawless_sapphire",
            "item.component.impl.socketables.runes.attraction.AttractionRune, attraction",
            "item.component.impl.socketables.runes.brutality.BrutalityRune, brutality",
            "item.component.impl.socketables.runes.detonation.DetonationRune, detonation",
            "item.component.impl.socketables.runes.essence.EssenceRune, essence",
            "item.component.impl.socketables.runes.ferocity.FerocityRune, ferocity",
            "item.component.impl.socketables.runes.flameguard.FlameguardRune, flameguard",
            "item.component.impl.socketables.runes.forestwright.ForestwrightRune, foreswright",
            "item.component.impl.socketables.runes.greed.GreedRune, pickpocket",
            "item.component.impl.socketables.runes.hookmaster.HookmasterRune, hookmaster",
            "item.component.impl.socketables.runes.momentum.MomentumRune, momentum",
            "item.component.impl.socketables.runes.moonseer.MoonseerRune, moonseer",
            "item.component.impl.socketables.runes.recovery.RecoveryRune, recovery",
            "item.component.impl.socketables.runes.scorching.ScorchingRune, scorching",
            "item.component.impl.socketables.runes.slayer.SlayerRune, slayer",
            "item.component.impl.socketables.runes.stonecaller.StonecallerRune, stonecaller",
            "item.component.impl.socketables.runes.unbreaking.UnbreakingRune, unbreaking",
            "item.component.impl.socketables.runes.vampirism.VampirismRune, vampirism",
            "item.component.impl.socketables.runes.wanderer.WandererRune, wanderer",
    })
    void eachKeyIsUnchanged(String type, String value) throws ReflectiveOperationException, IOException {
        // The key the plugin instance used to build: Paper takes the namespace from the plugin's name in its
        // paper-plugin.yml, lowercased.
        final PluginMeta meta = mock(PluginMeta.class, CALLS_REAL_METHODS);
        when(meta.getName()).thenReturn(pluginName());
        final Plugin core = mock(Plugin.class);
        when(core.namespace()).thenAnswer(invocation -> meta.namespace());

        final Object key = Class.forName(CORE + type).getField("KEY").get(null);

        assertEquals(new NamespacedKey(core, value), key);
    }

    private static String pluginName() throws IOException {
        try (InputStream yml = ComponentKeysTest.class.getClassLoader().getResourceAsStream("paper-plugin.yml")) {
            final String text = new String(Objects.requireNonNull(yml).readAllBytes(), StandardCharsets.UTF_8);
            return text.lines().filter(line -> line.startsWith("name:"))
                    .map(line -> line.substring("name:".length()).trim())
                    .findFirst().orElseThrow();
        }
    }
}
