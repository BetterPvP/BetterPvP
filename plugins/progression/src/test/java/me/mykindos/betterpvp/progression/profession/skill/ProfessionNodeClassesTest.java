package me.mykindos.betterpvp.progression.profession.skill;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The node loader skips a node whose class is missing, so a typo silently drops it from the tree. */
class ProfessionNodeClassesTest {

    @ParameterizedTest
    @ValueSource(strings = {"fishing/fishing.yml", "woodcutting/woodcutting.yml"})
    void everyNodeNamesAClassThatExists(String file) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        try (InputStream in = getClass().getResourceAsStream("/configs/professions/" + file)) {
            assertNotNull(in, file);
            config.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        ConfigurationSection nodes = config.getConfigurationSection("nodes");
        assertNotNull(nodes, file);

        List<String> missing = new ArrayList<>();
        for (String node : nodes.getKeys(false)) {
            String className = nodes.getString(node + ".class");
            try {
                Class.forName(className, false, getClass().getClassLoader());
            } catch (ClassNotFoundException | NullPointerException e) {
                missing.add(node + " -> " + className);
            }
        }
        assertEquals(List.of(), missing);
    }
}
