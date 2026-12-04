package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every {@link SkillAugment} Champions knows. Registering an augment registers each of its tiers with core's
 * {@link SocketableRegistry}, together with that tier's {@link AugmentCrystalItem}, so items holding it load with it
 * and the Imbuement Pedestal can socket it.
 */
@Singleton
@CustomLog
public class SkillAugmentRegistry implements Reloadable {

    static final String CONFIG = "augments";

    private final SocketableRegistry socketableRegistry;
    private final ItemRegistry itemRegistry;
    private final AugmentItemTypes itemTypes;
    private final AugmentConfig config;
    private final AugmentUsability usability;

    private final Map<String, SkillAugment> augments = new LinkedHashMap<>();
    private final Map<NamespacedKey, SkillAugmentTier> tiers = new LinkedHashMap<>();
    private final Map<NamespacedKey, AugmentCrystalItem> crystals = new LinkedHashMap<>();
    private final AugmentReroll reroll = new AugmentReroll(this::getAugments);

    @Inject
    SkillAugmentRegistry(Champions champions, SocketableRegistry socketableRegistry, ItemRegistry itemRegistry,
                         SkillAugmentUsability usability) {
        this(socketableRegistry, itemRegistry, new ItemRegistryAugmentItemTypes(itemRegistry),
                new AugmentConfig() {
                    @Override
                    public <T> @NotNull T get(@NotNull String path, @NotNull T defaultValue, @NotNull Class<T> type) {
                        return champions.getConfig(CONFIG).getOrSaveObject(path, defaultValue, type);
                    }
                }, usability);
    }

    SkillAugmentRegistry(SocketableRegistry socketableRegistry, ItemRegistry itemRegistry, AugmentItemTypes itemTypes,
            AugmentConfig config) {
        this(socketableRegistry, itemRegistry, itemTypes, config, AugmentUsability.ANYWHERE);
    }

    SkillAugmentRegistry(SocketableRegistry socketableRegistry, ItemRegistry itemRegistry, AugmentItemTypes itemTypes,
            AugmentConfig config, AugmentUsability usability) {
        this.socketableRegistry = socketableRegistry;
        this.itemRegistry = itemRegistry;
        this.itemTypes = itemTypes;
        this.config = config;
        this.usability = usability;
    }

    /**
     * Registers every launch augment that isn't registered yet.
     */
    public void registerLaunchAugments() {
        reroll.load(config);
        for (SkillAugment augment : SkillAugments.launch()) {
            if (!augments.containsKey(augment.getId())) {
                register(augment);
            }
        }
    }

    /**
     * Loads {@code augment}'s values from config and registers each of its tiers and their crystals with core.
     */
    public void register(@NotNull SkillAugment augment) {
        Preconditions.checkArgument(!augments.containsKey(augment.getId()), "Augment %s is already registered",
                augment.getId());
        augment.load(config);
        augments.put(augment.getId(), augment);
        for (int tier = 1; tier <= augment.getTiers(); tier++) {
            final SkillAugmentTier socketable = new SkillAugmentTier(augment, tier, itemTypes, usability);
            final AugmentCrystalItem crystal = new AugmentCrystalItem(socketable);
            itemRegistry.registerItem(augment.crystalKey(tier), crystal);
            socketableRegistry.register(socketable, crystal);
            tiers.put(socketable.getKey(), socketable);
            crystals.put(socketable.getKey(), crystal);
        }
        log.info("Registered augment {} with {} tiers", augment.getId(), augment.getTiers()).submit();
    }

    /**
     * @return every registered augment, in the order they were registered
     */
    public @NotNull Collection<SkillAugment> getAugments() {
        return Collections.unmodifiableCollection(augments.values());
    }

    /**
     * @param id an augment id, such as {@code sword-mastery}
     */
    public @NotNull Optional<SkillAugment> getAugment(@NotNull String id) {
        return Optional.ofNullable(augments.get(SkillAugment.normaliseId(id)));
    }

    /**
     * @param key a socketable key, such as {@code champions:multishot_2}
     * @return the augment tier socketed under that key
     */
    public @NotNull Optional<SkillAugmentTier> getTier(@NotNull NamespacedKey key) {
        return Optional.ofNullable(tiers.get(key));
    }

    /**
     * @return the crystal of every tier of every augment, lowest tier first
     */
    public @NotNull List<AugmentCrystalItem> getCrystals() {
        return List.copyOf(crystals.values());
    }

    /**
     * @return the crystal of every tier of {@code augment}, lowest tier first
     */
    public @NotNull List<AugmentCrystalItem> getCrystals(@NotNull SkillAugment augment) {
        final List<AugmentCrystalItem> result = new ArrayList<>(augment.getTiers());
        for (int tier = 1; tier <= augment.getTiers(); tier++) {
            final AugmentCrystalItem crystal = crystals.get(augment.socketableKey(tier));
            if (crystal != null) {
                result.add(crystal);
            }
        }
        return result;
    }

    /**
     * @return the 3-to-1 reroll over every registered augment, with its odds from config
     */
    public @NotNull AugmentReroll getReroll() {
        return reroll;
    }

    @Override
    public void reload() {
        augments.values().forEach(augment -> augment.load(config));
        reroll.load(config);
    }
}
