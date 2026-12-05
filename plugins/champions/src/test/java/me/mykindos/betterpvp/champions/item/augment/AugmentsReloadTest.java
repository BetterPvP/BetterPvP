package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reloading {@code augments.yml} reaches players already online: an augment switched off stops applying to them
 * straight away, not when they next change their build or equipment.
 */
@DisplayName("Reloading augments")
class AugmentsReloadTest {

    private static final AugmentItemTypes NO_ITEMS = new AugmentItemTypes() {
        @Override
        public @Nullable SkillType weaponType(@NotNull Item item) {
            return null;
        }

        @Override
        public boolean isArmor(@NotNull Item item) {
            return false;
        }

        @Override
        public @Nullable Role armorRole(@NotNull Item item) {
            return null;
        }
    };

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an augment disabled by a reload no longer applies to an online player whose augments were cached")
    void disabledAugmentStopsApplying() {
        final PlayerMock player = server.addPlayer();
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        final SkillAugment swiftness = AugmentCatalogue.byId().get("swiftness");
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        final AtomicReference<AugmentsConfig> config =
                new AtomicReference<>(AugmentsConfig.read(file, List.of(swiftness)));
        final SkillAugmentRegistry registry = new SkillAugmentRegistry(List.of(swiftness),
                mock(SocketableRegistry.class), mock(ItemRegistry.class), NO_ITEMS, config::get);
        registry.registerLaunchAugments();
        final SkillAugmentTier tier = registry.getTier(swiftness.socketableKey(1)).orElseThrow();

        final AtomicInteger tick = new AtomicInteger();
        final AugmentResolver resolver = new AugmentResolver(item -> SkillType.SWORD, item -> List.of(tier),
                (who, skill) -> true, tick::get);
        final SkillChainProvider skillChains = mock(SkillChainProvider.class);
        final AugmentsReload reload = new AugmentsReload(registry, resolver, skillChains);
        final Skill skill = swordSkill();
        assertTrue(resolver.getAugments(player, skill).has(GenericAugments.SWIFTNESS));

        // What the plugin's reload does: the config is read again, then the augments reload
        file.set("swiftness.enabled", false);
        config.set(AugmentsConfig.read(file, List.of(swiftness)));
        tick.incrementAndGet();
        reload.reload();
        tick.incrementAndGet();

        assertFalse(registry.getState(swiftness).enabled());
        assertFalse(resolver.getAugments(player, skill).has(GenericAugments.SWIFTNESS),
                "the cached augments were worked out again");
        verify(skillChains).invalidate(player);
    }

    private static Skill swordSkill() {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn("Static Lazer");
        when(skill.getClassType()).thenReturn(Role.MAGE);
        when(skill.getType()).thenReturn(SkillType.SWORD);
        when(skill.getSkillTags()).thenReturn(Set.of());
        for (SkillTag tag : SkillTag.values()) {
            when(skill.hasSkillTag(tag)).thenReturn(false);
        }
        return skill;
    }
}
