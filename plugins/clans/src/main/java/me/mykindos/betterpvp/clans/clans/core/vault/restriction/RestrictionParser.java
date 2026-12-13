package me.mykindos.betterpvp.clans.clans.core.vault.restriction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.leveling.ClanPerk;
import me.mykindos.betterpvp.clans.clans.leveling.ClanPerkManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Singleton
public final class RestrictionParser {

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;

    @Inject
    RestrictionParser(ItemRegistry itemRegistry, ItemFactory itemFactory) {
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
    }

    public VaultRestriction parse(ConfigurationSection section) {
        if (section.contains("type")) {
            final String typeStr = Objects.requireNonNull(section.getString("type"));
            final Material material = Material.matchMaterial(typeStr);
            if (material == null) {
                throw new IllegalArgumentException("Invalid material type: " + typeStr);
            }
            final String modelStr = section.getString("model");
            final Key model = modelStr == null ? null : Key.key(modelStr);
        
            return createTypeRestriction(section, material, model);
        }
    
        if (section.contains("rarity")) {
            final String rarityStr = Objects.requireNonNull(section.getString("rarity"));
            ItemRarity rarity = ItemRarity.valueOf(rarityStr.toUpperCase());
        
            return createRarityRestriction(section, rarity);
        }
    
        if (section.contains("item")) {
            final String itemKey = Objects.requireNonNull(section.getString("item"));
            final BaseItem item = itemRegistry.getItem(itemKey);
            return createItemRestriction(section, item);
        }
    
        throw new IllegalArgumentException("Invalid restriction configuration: " + section.getCurrentPath());
    }

    private TypeRestriction createTypeRestriction(ConfigurationSection section, Material material, Key model) {
        if (!section.contains("allowed")) {
            return new TypeRestriction(0, material, model);
        }
        if (section.isInt("allowed")) {
            return new TypeRestriction(section.getInt("allowed"), material, model);
        }
        final List<String> allowed = section.getStringList("allowed");
        return new TypeRestriction(parsePerks(allowed), material, model);
    }

    private RarityRestriction createRarityRestriction(ConfigurationSection section, ItemRarity rarity) {
        if (!section.contains("allowed")) {
            return new RarityRestriction(0, rarity, itemFactory);
        }
        if (section.isInt("allowed")) {
            return new RarityRestriction(section.getInt("allowed"), rarity, itemFactory);
        }
        final List<String> allowed = section.getStringList("allowed");
        return new RarityRestriction(parsePerks(allowed), rarity, itemFactory);
    }

    private ItemRestriction createItemRestriction(ConfigurationSection section, BaseItem item) {
        if (!section.contains("allowed")) {
            return new ItemRestriction(0, item, itemFactory);
        }
        if (section.isInt("allowed")) {
            return new ItemRestriction(section.getInt("allowed"), item, itemFactory);
        }
        final List<String> allowed = section.getStringList("allowed");
        return new ItemRestriction(parsePerks(allowed), item, itemFactory);
    }

    private @NotNull Map<ClanPerk, @NotNull Integer> parsePerks(List<String> allowed) {
        final Map<ClanPerk, Integer> perks = new HashMap<>();
        for (String perk : allowed) {
            String[] split = perk.split(":");
            if (split.length != 2) {
                throw new IllegalArgumentException("Invalid perk: " + perk);
            }

            ClanPerk found = ClanPerkManager.getInstance().getObjects().get(split[0]);
            if (found == null) {
                throw new IllegalArgumentException("Invalid perk: " + split[0]);
            }

            if (perks.containsKey(found)) {
                throw new IllegalArgumentException("Duplicate perk: " + split[0]);
            }

            int level = Integer.parseInt(split[1]);
            perks.put(found, level);
        }
        return perks;
    }

    private Class<?> parseClass(String type) {
        try {
            return Class.forName(type);
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("Invalid type: " + type);
        }
    }

}