package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.bukkit.configuration.file.YamlConfiguration.loadConfiguration;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A site whose entry can't say where its world comes from is left out, and a value the catalogue doesn't know falls
 * back to the default rather than losing the site.
 */
@DisplayName("Reading a site catalogue that has mistakes in it")
class SiteRegistryConfigTest {

    private static final String CATALOGUE = """
            loose: "not a section"
            nowhere:
              display-name: Nowhere
            empty:
              world:
                from: "templates/x"
            odd:
              world:
                own: "odd"
              icon: NOT_A_BLOCK
              lifecycle: forever
              rejoin: sometimes
              role: lobby
              rejoin-at: SPAWN-POINT
              selection: whoever
            camp:
              world:
                slime: "camps/"
                from: "camp_template"
            """;

    private final Core core = mock(Core.class);

    private SiteRegistry load(String yaml) {
        final SiteRegistry registry = new SiteRegistry(core);
        registry.load(loadConfiguration(new StringReader(yaml)));
        return registry;
    }

    @Test
    @DisplayName("entries without a world, or whose world names no source, are left out")
    void incompleteEntriesAreSkipped() {
        final SiteRegistry registry = load(CATALOGUE);

        assertEquals(List.of("camp", "odd"), registry.all().stream().map(Site::getId).sorted().toList());
        assertTrue(registry.get("nowhere").isEmpty());
        assertTrue(registry.get("empty").isEmpty());
        assertTrue(registry.get("loose").isEmpty());
    }

    @Test
    @DisplayName("an unknown icon, lifecycle, role, rejoin or selection falls back to its default")
    void unknownValuesFallBack() {
        final Site odd = load(CATALOGUE).get("odd").orElseThrow();

        assertEquals(Material.GRASS_BLOCK, odd.getIcon());
        assertEquals(SitePolicy.Lifecycle.PERMANENT, odd.getPolicy().getLifecycle());
        assertEquals(ServerRole.ALL, odd.getPolicy().getRole());
        assertEquals(SitePolicy.Rejoin.ANCHOR, odd.getPolicy().getRejoin());
        assertEquals(SitePolicy.RejoinAt.SPAWN_POINT, odd.getPolicy().getRejoinAt());
        assertEquals(Selection.fillFirst().getClass(), odd.getPolicy().getSelection().getClass());
    }

    @Test
    @DisplayName("reloading reads the sites file again, replacing what was there")
    void reload() throws InvalidConfigurationException {
        final ExtendedYamlConfiguration first = new ExtendedYamlConfiguration();
        first.loadFromString(CATALOGUE);
        final ExtendedYamlConfiguration second = new ExtendedYamlConfiguration();
        second.loadFromString("""
                harbour:
                  world:
                    clone: "templates/harbour"
                """);
        when(core.getConfig("sites")).thenReturn(first, second);
        final SiteRegistry registry = new SiteRegistry(core);

        registry.reload();
        assertTrue(registry.get("camp").isPresent());

        registry.reload();
        assertTrue(registry.get("camp").isEmpty());
        assertTrue(registry.get("HARBOUR").isPresent());
    }
}
