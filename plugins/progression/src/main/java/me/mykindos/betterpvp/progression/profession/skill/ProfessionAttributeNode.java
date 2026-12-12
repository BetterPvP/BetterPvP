package me.mykindos.betterpvp.progression.profession.skill;

import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profile.ProfessionProfile;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@CustomLog
public class ProfessionAttributeNode extends ProfessionNode {

    @Getter
    private final Map<IProfessionAttribute, AttributeConfig> attributes = new HashMap<>();

    private final ProfessionNodeManager nodeManager;

    ProfessionAttributeNode(String name, Progression progression, ProfessionProfileManager profileManager,
                            ProfessionNodeManager nodeManager) {
        super(name, progression, profileManager);
        this.nodeManager = nodeManager;
    }

    ProfessionAttributeNode(String name, int maxLevel, Map<IProfessionAttribute, AttributeConfig> attributeData,
                            Progression progression, ProfessionProfileManager profileManager,
                            ProfessionNodeManager nodeManager) {
        super(name, progression, profileManager);
        this.nodeManager = nodeManager;
        this.dataInitialized = true;
        this.setMaxLevel(maxLevel);
        this.attributes.putAll(attributeData);
    }


    @Override
    public Material getIcon() {
        return Material.SNOW;
    }

    @Override
    public net.kyori.adventure.text.Component[] getDescription(int level) {
        List<net.kyori.adventure.text.Component> desc = new ArrayList<>();
        attributes.forEach((attribute, config) -> {
            final double value = config.getBaseValue() + (Math.max(level - 1, 0) * config.getPerLevel());
            final double displayValue = attribute.getDisplayValue(value);

            final String formatted = UtilFormat.formatNumber(displayValue, 3) + attribute.getOperation();
            final net.kyori.adventure.text.format.NamedTextColor valueColor;
            final String prefix;
            if (displayValue > 0) {
                valueColor = net.kyori.adventure.text.format.NamedTextColor.GREEN;
                prefix = "+";
            } else if (displayValue < 0) {
                valueColor = net.kyori.adventure.text.format.NamedTextColor.RED;
                prefix = "";
            } else {
                valueColor = net.kyori.adventure.text.format.NamedTextColor.YELLOW;
                prefix = "";
            }

            // Build as components so the (translatable) attribute description resolves per-viewer.
            desc.add(net.kyori.adventure.text.Component.text(prefix + formatted, valueColor)
                    .append(net.kyori.adventure.text.Component.space())
                    .append(attribute.getDescriptionComponent()
                            .colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.WHITE)));
        });
        return desc.toArray(new net.kyori.adventure.text.Component[0]);
    }

    @Override
    public void loadConfig() {
        super.loadConfig();

        attributes.clear();

        List<Map<String, Object>> attributesList = getConfig("attributes", new ArrayList<>(), List.class);

        for (Map<String, Object> attributeConfig : attributesList) {
            try {
                String attributeName = (String) attributeConfig.get("attribute");
                IProfessionAttribute attribute = nodeManager.getAttributeByNodeId(attributeName).orElse(null);
                if (attribute == null) {
                    log.error("Unknown attribute '{}' in config for node", attributeName).submit();
                    continue;
                }

                double baseValue = ((Number) attributeConfig.getOrDefault("base", 0.0)).doubleValue();
                double perLevel = ((Number) attributeConfig.getOrDefault("per_level", 0.0)).doubleValue();

                attributes.put(attribute, new AttributeConfig(baseValue, perLevel));
            } catch (Exception e) {
                log.error("Error loading attribute config: {}", e.getMessage()).submit();
            }
        }

    }

    /**
     * Get the player's profession profile
     * @param player The player
     * @return The player's profession profile, or null if not found
     */
    protected ProfessionProfile getPlayerProfile(Player player) {
        return professionProfileManager.getObject(player.getUniqueId().toString()).orElse(null);
    }

    /**
     * Get the value of an attribute for a player at their current level
     * 
     * @param player The player
     * @param attribute The attribute to get
     * @return The value of the attribute for the player
     */
    public double getAttributeValue(Player player, IProfessionAttribute attribute) {
        AttributeConfig config = attributes.get(attribute);
        if (config == null) {
            return 0.0;
        }

        ProfessionProfile profile = getPlayerProfile(player);
        if (profile == null) {
            return 0.0;
        }

        int level = getPlayerNodeLevel(profile);
        return config.getBaseValue() + (config.getPerLevel() * level);
    }

    /**
     * Configuration for an attribute
     */
    @Getter
    public static class AttributeConfig {
        private final double baseValue;
        private final double perLevel;

        public AttributeConfig(double baseValue, double perLevel) {
            this.baseValue = baseValue;
            this.perLevel = perLevel;
        }
    }
}
