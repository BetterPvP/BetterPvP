package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import com.google.common.base.Suppliers;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Every {@link SkillAugment} Champions knows. Registering an augment registers each of its tiers with core's
 * {@link SocketableRegistry}, together with that tier's {@link AugmentCrystalItem}, so items holding it load with it
 * and the Imbuement Pedestal can socket it.
 * <p>
 * <b>Implemented.</b> A behaviour override augment does something only once a {@link SkillOverride} is bound for it.
 * One with none bound is registered (items holding it still load) but marked not implemented, which makes it
 * unobtainable ({@link SkillAugment#isObtainable()}): rerolls never give it and the pedestal refuses it. Binding its
 * override un-gates it, with nothing else to change.
 * <p>
 * <b>Catalogue.</b> Each class contributes its own augments to a Dagger set from its {@code <Class>Augments} module,
 * and {@link GenericAugments} the ones for any class. A set has no order, so the registry sorts it by {@link #ORDER},
 * which is the order {@link #getAugments()} lists them in: for {@code /augments} and for the reroll's walk over them.
 */
@Singleton
@CustomLog
public class SkillAugmentRegistry implements Reloadable {

    static final String CONFIG = "augments";

    /**
     * The order augments are registered and listed in: by kind (level, stat, generic override, skill override), then
     * by class in {@link Role} order with generic augments first, then by target and skill slot, then by id. It
     * depends only on what each augment is, so adding one never moves the others' places among their peers.
     */
    public static final Comparator<SkillAugment> ORDER = Comparator.comparing(SkillAugment::getKind)
            .thenComparing(SkillAugment::getSkillRole, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(SkillAugment::getTarget)
            .thenComparing(SkillAugment::getSkillType, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(SkillAugment::getId);

    private final SocketableRegistry socketableRegistry;
    private final ItemRegistry itemRegistry;
    private final AugmentItemTypes itemTypes;
    private final AugmentConfig config;
    private final AugmentUsability usability;
    private final Predicate<SkillAugment> implemented;
    /** Every augment the modules contribute, in {@link #ORDER}. */
    private final List<SkillAugment> catalogue;

    private final Map<String, SkillAugment> augments = new LinkedHashMap<>();
    private final Map<NamespacedKey, SkillAugmentTier> tiers = new LinkedHashMap<>();
    private final Map<NamespacedKey, AugmentCrystalItem> crystals = new LinkedHashMap<>();
    /** The keys of tiers augments no longer have, each to the tier it now loads as. */
    private final Map<NamespacedKey, SkillAugmentTier> legacyTiers = new LinkedHashMap<>();
    private final AugmentReroll reroll = new AugmentReroll(this::getAugments);

    @Inject
    SkillAugmentRegistry(Champions champions, Set<SkillAugment> catalogue, SocketableRegistry socketableRegistry,
                         ItemRegistry itemRegistry, SkillAugmentUsability usability,
                         Provider<Set<SkillOverride>> overrides) {
        this(catalogue, socketableRegistry, itemRegistry, new ItemRegistryAugmentItemTypes(itemRegistry),
                new AugmentConfig() {
                    @Override
                    public <T> @NotNull T get(@NotNull String path, @NotNull T defaultValue, @NotNull Class<T> type) {
                        return champions.getConfig(CONFIG).getOrSaveObject(path, defaultValue, type);
                    }
                }, usability, implementedBy(overrides::get));
    }

    /**
     * A registry in which every augment is implemented and usable anywhere it targets.
     */
    SkillAugmentRegistry(Collection<SkillAugment> catalogue, SocketableRegistry socketableRegistry,
            ItemRegistry itemRegistry, AugmentItemTypes itemTypes, AugmentConfig config) {
        this(catalogue, socketableRegistry, itemRegistry, itemTypes, config, AugmentUsability.ANYWHERE);
    }

    /**
     * A registry in which every augment is implemented.
     */
    SkillAugmentRegistry(Collection<SkillAugment> catalogue, SocketableRegistry socketableRegistry,
            ItemRegistry itemRegistry, AugmentItemTypes itemTypes, AugmentConfig config, AugmentUsability usability) {
        this(catalogue, socketableRegistry, itemRegistry, itemTypes, config, usability, augment -> true);
    }

    /**
     * @param catalogue   every augment to register, in any order
     * @param implemented whether an augment's behaviour exists; see {@link #implementedBy}
     */
    SkillAugmentRegistry(Collection<SkillAugment> catalogue, SocketableRegistry socketableRegistry,
            ItemRegistry itemRegistry, AugmentItemTypes itemTypes, AugmentConfig config, AugmentUsability usability,
            Predicate<SkillAugment> implemented) {
        this.catalogue = catalogue.stream().sorted(ORDER).toList();
        this.socketableRegistry = socketableRegistry;
        this.itemRegistry = itemRegistry;
        this.itemTypes = itemTypes;
        this.config = config;
        this.usability = usability;
        this.implemented = implemented;
    }

    /**
     * @param overrides every bound override behaviour, read once when first asked
     * @return whether an augment is implemented: level and stat augments always are, a behaviour override is when at
     * least one {@link SkillOverride} is bound for its id
     */
    static @NotNull Predicate<SkillAugment> implementedBy(
            @NotNull Supplier<? extends Set<SkillOverride>> overrides) {
        final Supplier<Set<String>> ids = Suppliers.memoize(
                () -> overrides.get().stream()
                        .map(override -> SkillAugment.normaliseId(override.getAugmentId()))
                        .collect(Collectors.toUnmodifiableSet()));
        return augment -> !augment.getKind().isOverride() || ids.get().contains(augment.getId());
    }

    /**
     * Registers every augment of the catalogue that isn't registered yet, in {@link #ORDER}.
     */
    public void registerLaunchAugments() {
        reroll.load(config);
        for (SkillAugment augment : catalogue) {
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
        load(augment);
        augment.setImplemented(implemented.test(augment));
        if (!augment.isImplemented()) {
            log.warn("Augment {} has no behaviour bound, so it can't be obtained or socketed", augment.getId())
                    .submit();
        }
        augments.put(augment.getId(), augment);
        for (int tier = 1; tier <= augment.getTiers(); tier++) {
            final SkillAugmentTier socketable = new SkillAugmentTier(augment, tier, itemTypes, usability);
            final AugmentCrystalItem crystal = new AugmentCrystalItem(socketable);
            itemRegistry.registerItem(augment.crystalKey(tier), crystal);
            socketableRegistry.register(socketable, crystal);
            tiers.put(socketable.getKey(), socketable);
            crystals.put(socketable.getKey(), crystal);
        }
        registerLegacyKeys(augment);
        log.info("Registered augment {} with {} tiers", augment.getId(), augment.getTiers()).submit();
    }

    /**
     * Makes crystals and sockets saved at a tier {@code augment} no longer has load as its top tier.
     */
    private void registerLegacyKeys(@NotNull SkillAugment augment) {
        final SkillAugmentTier top = tiers.get(augment.socketableKey(augment.legacyTier()));
        for (NamespacedKey legacy : augment.legacySocketableKeys()) {
            socketableRegistry.registerAlias(legacy, top);
            itemRegistry.registerAlias(new NamespacedKey(legacy.getNamespace(), legacy.getKey() + "_crystal"),
                    augment.crystalKey(augment.legacyTier()));
            legacyTiers.put(legacy, top);
        }
    }

    /**
     * @return every registered augment, in the order they were registered
     */
    public @NotNull Collection<SkillAugment> getAugments() {
        return Collections.unmodifiableCollection(augments.values());
    }

    /**
     * @return every registered augment players can get: enabled, and with its behaviour in the game
     */
    public @NotNull List<SkillAugment> getObtainableAugments() {
        return augments.values().stream().filter(SkillAugment::isObtainable).toList();
    }

    /**
     * @param id an augment id, such as {@code sword-mastery}
     */
    public @NotNull Optional<SkillAugment> getAugment(@NotNull String id) {
        return Optional.ofNullable(augments.get(SkillAugment.normaliseId(id)));
    }

    /**
     * @param key a socketable key, such as {@code champions:multishot_2}
     * @return the augment tier socketed under that key; a key of a tier the augment no longer has gives its top tier
     */
    public @NotNull Optional<SkillAugmentTier> getTier(@NotNull NamespacedKey key) {
        final SkillAugmentTier tier = tiers.get(key);
        return Optional.ofNullable(tier != null ? tier : legacyTiers.get(key));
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
        augments.values().forEach(this::load);
        reroll.load(config);
    }

    private void load(@NotNull SkillAugment augment) {
        for (String path : augment.load(config)) {
            log.warn("Augment value {} goes the other way from its default, which its description can't say, "
                    + "so the default is used", path).submit();
        }
    }
}
