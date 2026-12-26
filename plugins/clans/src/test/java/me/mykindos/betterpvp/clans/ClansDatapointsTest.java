package me.mykindos.betterpvp.clans;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import me.mykindos.betterpvp.clans.clans.zone.ZoneDatapoints;
import me.mykindos.betterpvp.clans.world.camp.CampDatapoints;
import me.mykindos.betterpvp.clans.world.resource.ResourceDatapoints;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The names builders can pick for a datapoint are those in the shipped config files")
class ClansDatapointsTest {

    private static final File CONFIGS = new File("src/main/resources/configs");

    @Test
    void resources() {
        final Set<String> names = new TreeSet<>();
        for (File file : new File(CONFIGS, "scenes/props").listFiles()) {
            names.add(YamlConfiguration.loadConfiguration(file).getString("match.name"));
        }
        final Set<String> offered = new TreeSet<>(choices(ResourceDatapoints.TREE, "resource"));
        offered.addAll(choices(ResourceDatapoints.AREA, "resource"));
        assertEquals(names, offered);
    }

    @Test
    void zones() {
        final Set<String> names = new HashSet<>(YamlConfiguration.loadConfiguration(new File(CONFIGS, "zones/veloran.yml")).getKeys(false));
        // The training mine is a resource too, and that type covers both
        names.removeAll(choices(ResourceDatapoints.AREA, "resource"));
        assertEquals(names, choices(ZoneDatapoints.ZONE, "zone"));
    }

    @Test
    void structuresAndUpgrades() {
        final ConfigurationSection structures = YamlConfiguration.loadConfiguration(new File(CONFIGS, "camps.yml"))
                .getConfigurationSection("structures");
        final Set<String> upgrades = new HashSet<>();
        for (String structure : structures.getKeys(false)) {
            final ConfigurationSection section = structures.getConfigurationSection(structure + ".upgrades");
            if (section != null) {
                upgrades.addAll(section.getKeys(false));
            }
        }
        assertEquals(structures.getKeys(false), choices(CampDatapoints.START, "structure"));
        assertEquals(upgrades, choices(CampDatapoints.UPGRADE, "upgrade"));
        // What builders see in their place
        for (String structure : structures.getKeys(false)) {
            assertEquals(structures.getMapList(structure + ".stages").getFirst().get("schematic"),
                    CampDatapoints.START.structureOf(Map.of("structure", structure)).orElseThrow());
            final ConfigurationSection pieces = structures.getConfigurationSection(structure + ".upgrades");
            for (String upgrade : pieces == null ? Set.<String>of() : pieces.getKeys(false)) {
                assertEquals(pieces.getString(upgrade + ".piece"), CampDatapoints.UPGRADE.structureOf(Map.of("upgrade", upgrade)).orElseThrow());
            }
        }
    }

    @Test
    @DisplayName("Each type can be saved: what its name is made of is filled in, and what a property needs is there")
    void complete() {
        final Set<String> ids = new HashSet<>();
        for (DatapointType type : ClansDatapoints.TYPES) {
            assertTrue(ids.add(type.getId()), type.getId());
            if (type.getRegionProperty() != null) {
                assertTrue(type.property(type.getRegionProperty()).isRequired(), type.getId());
            }
            type.getProperties().stream().map(DatapointProperty::getNeeds).filter(Objects::nonNull).forEach(type::property);
        }
    }

    private static Set<String> choices(DatapointType type, String property) {
        return new HashSet<>(type.property(property).getChoices());
    }
}
