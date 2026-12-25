package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemEvent;
import me.mykindos.betterpvp.core.logging.item.RecordedItemTrail;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

/**
 * The launch augments as Champions registers them with core, on the real component.
 */
@DisplayName("The skill augment registry")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SkillAugmentRegistryTest {

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry registry;
    private List<Skill> skills;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings(AugmentsFeature.class);
        // Core's UUIDBuilder gives these items their id, but only when they don't stack. Paper reads a crystal's stack
        // size as 1 and MockBukkit reads it as 64, so the ids are handed out here by rarity alone
        harness.getServices().itemFactory().registerPersistentBuilder(instance ->
                instance.getRarity().isImportant() ? instance.withComponent(new UUIDProperty()) : instance);
        registry = harness.getComponent().skillAugmentRegistry();
        final ChampionsSkillManager manager = harness.getComponent().skillManager();
        manager.loadSkills();
        skills = new ArrayList<>(manager.getObjects().values());
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("registers every augment the modules contribute, in its order, when the feature enables")
    void launchAugmentsRegistered() {
        assertEquals(AugmentCatalogue.all().stream().map(SkillAugment::getId).toList(),
                registry.getAugments().stream().map(SkillAugment::getId).toList());
    }

    @Test
    @DisplayName("gives core a socketable and an Augment Crystal for every tier")
    void everyTierRegisteredWithCore() {
        // The harness's socketable registry is a mock: core's own tests cover what it does with a registration
        final SocketableRegistry socketables = harness.getServices().socketableRegistry();
        final ArgumentCaptor<Socketable> registeredSocketables = ArgumentCaptor.forClass(Socketable.class);
        final ArgumentCaptor<SocketableItem> registeredItems = ArgumentCaptor.forClass(SocketableItem.class);
        verify(socketables, atLeastOnce()).register(registeredSocketables.capture(), registeredItems.capture());
        final Map<NamespacedKey, SocketableItem> registered = new HashMap<>();
        for (int i = 0; i < registeredSocketables.getAllValues().size(); i++) {
            registered.put(registeredSocketables.getAllValues().get(i).getKey(), registeredItems.getAllValues().get(i));
        }

        final ItemRegistry items = harness.getServices().itemRegistry();
        int tiers = 0;
        for (SkillAugment augment : registry.getAugments()) {
            for (int tier = 1; tier <= augment.getTiers(); tier++) {
                tiers++;
                final SocketableItem item = registered.get(augment.socketableKey(tier));
                assertTrue(item != null, "No socketable for " + augment.socketableKey(tier));
                final SkillAugmentTier augmentTier = (SkillAugmentTier) item.getSocketable();
                assertSame(augment, augmentTier.getAugment());
                assertEquals(tier, augmentTier.getTier());

                final AugmentCrystalItem crystal = (AugmentCrystalItem) items.getItem(augment.crystalKey(tier));
                assertSame(item, crystal);
                assertEquals(augment.rarity(tier),
                        harness.getServices().itemFactory().create(crystal).getRarity());
                assertFalse(augmentTier.canApply(crystal), "A crystal can't hold a crystal");
            }
        }
        assertEquals(AugmentCatalogue.all().stream().mapToInt(SkillAugment::getTiers).sum(), tiers);
        assertEquals(tiers, registry.getCrystals().size());
        assertEquals(tiers, registered.size());
    }

    @Test
    @DisplayName("a crystal or socket saved at a tier an override no longer has loads as its single tier")
    void oldTiersLoadAsTheSingleTier() {
        final SkillAugment multishot = registry.getAugment("multishot").orElseThrow();
        final SkillAugmentTier single = registry.getTier(multishot.socketableKey(1)).orElseThrow();
        final NamespacedKey third = new NamespacedKey(SkillAugment.NAMESPACE, "multishot_3");
        final NamespacedKey second = new NamespacedKey(SkillAugment.NAMESPACE, "multishot_2");

        assertEquals(List.of(second, third), multishot.legacySocketableKeys());
        assertSame(single, registry.getTier(third).orElseThrow());
        assertSame(single, registry.getTier(second).orElseThrow());
        verify(harness.getServices().socketableRegistry()).registerAlias(third, single);
        assertSame(harness.getServices().itemRegistry().getItem(multishot.crystalKey(1)),
                harness.getServices().itemRegistry().getItem(new NamespacedKey(SkillAugment.NAMESPACE,
                        "multishot_3_crystal")));
        assertEquals(1, multishot.clampTier(3));
        assertTrue(registry.getAugment("shadowstep").orElseThrow().legacySocketableKeys().isEmpty());
        assertTrue(registry.getAugment("swiftness").orElseThrow().legacySocketableKeys().isEmpty());
    }

    @Test
    @DisplayName("a plugin reload reads augments.yml again, and tiers registered before it read the new values")
    void reloadReadsTheConfigAgain() {
        final ExtendedYamlConfiguration file = harness.getPlugin().getConfig(SkillAugmentRegistry.CONFIG);
        final SkillAugment swiftness = registry.getAugment("swiftness").orElseThrow();
        final SkillAugmentTier second = registry.getTier(swiftness.socketableKey(2)).orElseThrow();
        final SkillAugment meteor = registry.getAugment("meteor").orElseThrow();
        final SkillAugmentTier meteorTier = registry.getTier(meteor.socketableKey(1)).orElseThrow();
        final Map<String, Object> before = new HashMap<>();
        for (String path : List.of("swiftness.tiers.2.cooldown-reduction", "swiftness.reroll-weight",
                "meteor.tiers.1.radius-multiplier")) {
            before.put(path, file.get(path));
        }
        try {
            file.set("swiftness.tiers.2.cooldown-reduction", 0.5);
            file.set("swiftness.reroll-weight", 0);
            // Meteor's description says it increases the radius, so a multiplier below 1 is refused with a warning
            file.set("meteor.tiers.1.radius-multiplier", 0.8);
            reloadPlugin();

            assertEquals(0.5, second.value(AugmentValueKeys.COOLDOWN_REDUCTION));
            assertEquals(0.5, registry.getState(swiftness).value(AugmentValueKeys.COOLDOWN_REDUCTION, 2));
            assertEquals(0.12, swiftness.defaultValue(AugmentValueKeys.COOLDOWN_REDUCTION, 2),
                    "the augment itself never changes");
            assertTrue(registry.getReroll().candidates(swiftness.rarity(2)).stream()
                    .noneMatch(candidate -> candidate.augment() == swiftness), "a reroll weight of 0 rolls nothing");
            assertEquals(1.5, meteorTier.value(AugmentValueKeys.RADIUS_MULTIPLIER),
                    "the default stands in for the refused value");
        } finally {
            before.forEach(file::set);
            reloadPlugin();
        }
        assertEquals(swiftness.defaultValue(AugmentValueKeys.COOLDOWN_REDUCTION, 2),
                second.value(AugmentValueKeys.COOLDOWN_REDUCTION));
    }

    @Test
    @DisplayName("aims every skill-specific augment at a real skill of the right slot")
    void skillSpecificTargetsExist() {
        for (SkillAugment augment : registry.getAugments()) {
            if (augment.getTarget() != AugmentTarget.SKILL) {
                continue;
            }
            final List<Skill> targets = skills.stream().filter(augment::appliesTo).toList();
            assertEquals(1 + augment.getAlternativeSkills().size(), targets.size(),
                    augment.getId() + " targets " + targets);
            for (Skill target : targets) {
                // The catalogue names the role and slot itself, and works the lore's skill name out of the class
                assertEquals(augment.getSkillType(), target.getType(), augment.getId());
                assertEquals(augment.getSkillRole(), target.getClassType(), augment.getId());
                assertEquals(target.getDisplayName(), Translations.component(
                        SkillAugment.skillNameKey(augment.getSkillRole(), target.getClass())), augment.getId());
            }
        }
    }

    @Test
    @DisplayName("lets every augment affect at least one skill")
    void everyAugmentAffectsSomething() {
        for (SkillAugment augment : registry.getAugments()) {
            assertTrue(skills.stream().anyMatch(augment::appliesTo), augment.getId() + " affects no skill");
        }
    }

    @Test
    @DisplayName("hands out every tier of an augment's crystals with /augments")
    void commandGivesEveryTier() {
        final PlayerMock admin = harness.join("AugmentAdmin");
        final PlayerMock target = harness.join("AugmentTarget");
        final AugmentsCommand command = new AugmentsCommand(registry, harness.getServices().itemFactory(),
                new RecordedItemTrail(harness.getServices().itemRegistry()).trail());

        command.execute(admin, harness.client(admin), target.getName(), "swiftness");

        final List<String> given = Arrays.stream(target.getInventory().getContents())
                .filter(Objects::nonNull)
                .map(this::socketableKey)
                .toList();
        assertEquals(List.of("champions:swiftness_1", "champions:swiftness_2", "champions:swiftness_3",
                "champions:swiftness_4"), given);
    }

    @Test
    @DisplayName("records who spawned each crystal that has an id, and for whom")
    void commandRecordsTheSpawn() {
        final PlayerMock admin = harness.join("AugmentAdmin4");
        final PlayerMock target = harness.join("AugmentTarget4");
        final RecordedItemTrail trail = new RecordedItemTrail(harness.getServices().itemRegistry());
        final AugmentsCommand command = new AugmentsCommand(registry, harness.getServices().itemFactory(),
                trail.trail());

        command.execute(admin, harness.client(admin), target.getName(), "meteor");

        final List<UUID> given = Arrays.stream(target.getInventory().getContents())
                .filter(Objects::nonNull)
                .flatMap(stack -> harness.getServices().itemFactory().fromItemStack(stack).stream())
                .flatMap(item -> item.getComponent(UUIDProperty.class).stream())
                .map(UUIDProperty::getUniqueId)
                .toList();
        assertEquals(1, given.size(), "Meteor's one crystal is legendary, so it has an id");
        assertEquals(given, trail.steps().stream().map(ItemEvent::getItem).toList());
        for (ItemEvent step : trail.steps()) {
            assertEquals(ItemAction.SPAWN, step.getAction());
            assertEquals(admin.getUniqueId(), step.getPlayer());
            assertEquals(target.getUniqueId(), step.getOtherPlayer());
        }
    }

    @Test
    @DisplayName("gives nothing for an augment it doesn't know")
    void commandRejectsUnknownAugment() {
        final PlayerMock admin = harness.join("AugmentAdmin2");
        final PlayerMock target = harness.join("AugmentTarget2");
        final AugmentsCommand command = new AugmentsCommand(registry, harness.getServices().itemFactory(),
                new RecordedItemTrail(harness.getServices().itemRegistry()).trail());

        command.execute(admin, harness.client(admin), target.getName(), "not-an-augment");

        assertTrue(Arrays.stream(target.getInventory().getContents()).allMatch(Objects::isNull));
    }

    @Test
    @DisplayName("only the behaviour overrides with a bound implementation are obtainable, on the real bindings")
    void unimplementedOverridesAreGated() {
        final List<String> gated = registry.getAugments().stream()
                .filter(augment -> !registry.getState(augment).implemented())
                .map(SkillAugment::getId)
                .toList();
        // Every role is on interactions (CLANS-228), so every override is implemented
        assertEquals(List.of(), gated);
        for (String id : List.of("shadowstep", "ambush", "juggernaut", "boomerang", "maelstrom", "grappling-hook",
                "crimson-tide", "blood-pact", "meteor", "glacial-wall", "cluster-bomb", "wildfire", "multishot",
                "echo", "shockwave", "overcharge", "headhunter", "aftershock", "rampage", "bellow")) {
            assertTrue(registry.getState(registry.getAugment(id).orElseThrow()).obtainable(), id);
        }
        assertFalse(registry.getObtainableAugments().stream().anyMatch(augment -> gated.contains(augment.getId())));
    }

    @Test
    @DisplayName("staff can still give an unimplemented crystal")
    void commandStillGivesUnimplemented() {
        final PlayerMock admin = harness.join("AugmentAdmin3");
        final PlayerMock target = harness.join("AugmentTarget3");
        final AugmentsCommand command = new AugmentsCommand(registry, harness.getServices().itemFactory(),
                new RecordedItemTrail(harness.getServices().itemRegistry()).trail());

        command.execute(admin, harness.client(admin), target.getName(), "cluster-bomb");

        assertEquals(List.of("champions:cluster_bomb_1"), Arrays.stream(target.getInventory().getContents())
                .filter(Objects::nonNull)
                .map(this::socketableKey)
                .toList());
    }

    private String socketableKey(ItemStack stack) {
        final SocketableItem item = (SocketableItem) harness.getServices().itemFactory().fromItemStack(stack)
                .orElseThrow().getBaseItem();
        return item.getSocketable().getKey().toString();
    }

    /** What {@code /champions reload} does after reading the files again. */
    private void reloadPlugin() {
        harness.getPlugin().getReloadables().forEach(Reloadable::reload);
    }
}
