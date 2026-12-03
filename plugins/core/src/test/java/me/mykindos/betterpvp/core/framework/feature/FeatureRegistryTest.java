package me.mykindos.betterpvp.core.framework.feature;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockRegistry;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.Tip;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FeatureRegistryTest {

    private final ArrayList<Reloadable> reloadables = new ArrayList<>();
    private final TipManager tipManager = new TipManager();
    private final BPvPPlugin plugin = mock(BPvPPlugin.class);
    private final CoreServices services = mock(CoreServices.class);
    private final AchievementManager achievementManager = mock(AchievementManager.class);

    FeatureRegistryTest() {
        when(plugin.getReloadables()).thenReturn(reloadables);
        when(plugin.getName()).thenReturn("Test");
        when(services.updateEventExecutor()).thenReturn(mock(UpdateEventExecutor.class));
        when(services.tipManager()).thenReturn(tipManager);
        when(services.leaderboardManager()).thenReturn(mock(LeaderboardManager.class));
        when(services.achievementManager()).thenReturn(achievementManager);
    }

    @Test
    void everyFeaturesContentIsRegisteredBeforeAnyFeatureEnables() {
        final Tip tip = mock(Tip.class);
        when(tip.getName()).thenReturn("fishing");
        final List<Boolean> tipPresentAtEnable = new ArrayList<>();

        final Feature first = new Feature() {
            @Override
            public void enable() {
                tipPresentAtEnable.add(tipManager.getObject("fishing").isPresent());
            }
        };
        final Feature second = new Feature() {
            @Override
            public FeatureContent content() {
                return FeatureContent.builder().tips(tip).build();
            }
        };

        final Map<Class<?>, Provider<Feature>> features = new LinkedHashMap<>();
        features.put(First.class, () -> first);
        features.put(Second.class, () -> second);
        new FeatureRegistry(plugin, mock(CommandLoader.class), services).enable(features);

        assertEquals(List.of(true), tipPresentAtEnable);
    }

    @Test
    void aReloadableIsReadOnceAndThenReloadedWithThePlugin() {
        final AtomicInteger reloads = new AtomicInteger();
        final Reloadable reloadable = reloads::incrementAndGet;
        final Feature feature = new Feature() {
            @Override
            public Collection<Reloadable> reloadables() {
                return List.of(reloadable);
            }
        };

        new FeatureRegistry(plugin, mock(CommandLoader.class), services).enable(Map.of(First.class, () -> feature));

        assertEquals(1, reloads.get());
        assertTrue(reloadables.contains(reloadable));
    }

    @Test
    void whatTheFeaturesRegisteredIsRecordedForTheScansToSkip() {
        final Command child = mock(Command.class);
        final Command parent = mock(Command.class);
        when(parent.getSubCommands()).thenReturn(List.of(child));
        final Tip tip = mock(Tip.class);
        when(tip.getName()).thenReturn("mining");
        final Reloadable reloadable = () -> {
        };
        final Feature feature = new Feature() {
            @Override
            public Collection<Command> commands() {
                return List.of(parent);
            }

            @Override
            public Collection<Reloadable> reloadables() {
                return List.of(reloadable);
            }

            @Override
            public FeatureContent content() {
                return FeatureContent.builder().tips(tip).build();
            }
        };

        final FeatureRegistry registry = new FeatureRegistry(plugin, mock(CommandLoader.class), services);
        registry.enable(Map.of(First.class, () -> feature));

        assertTrue(registry.registeredTypes().containsAll(
                List.of(parent.getClass(), child.getClass(), reloadable.getClass(), tip.getClass())));
    }

    @Test
    void aFeaturesSmartBlocksAreRegisteredAndRecordedForTheBlockScanToSkip() {
        final SmartBlockRegistry blocks = mock(SmartBlockRegistry.class);
        when(services.smartBlockRegistry()).thenReturn(blocks);
        final SmartBlock block = mock(SmartBlock.class);
        final Feature feature = new Feature() {
            @Override
            public FeatureContent content() {
                return FeatureContent.builder().smartBlocks(block).build();
            }
        };

        final FeatureRegistry registry = new FeatureRegistry(plugin, mock(CommandLoader.class), services);
        registry.enable(Map.of(First.class, () -> feature));

        verify(blocks).registerBlock(block);
        assertTrue(registry.registeredTypes().contains(block.getClass()));
    }

    @Test
    void anAchievementLoadersAchievementsAreRegisteredAndTheLoaderRecordedForTheScanToSkip() {
        final IAchievement achievement = mock(IAchievement.class);
        final NamespacedKey key = new NamespacedKey("test", "deaths_10");
        when(achievement.getNamespacedKey()).thenReturn(key);
        final IConfigAchievementLoader<IAchievement> loader = new IConfigAchievementLoader<>() {
            @Override
            public Collection<IAchievement> loadAchievements(ExtendedYamlConfiguration config) {
                return List.of(achievement);
            }

            @Override
            public NamespacedKey getTypeKey() {
                return new NamespacedKey("test", "deaths");
            }
        };
        final Feature feature = new Feature() {
            @Override
            public FeatureContent content() {
                return FeatureContent.builder().achievementLoaders(loader).build();
            }
        };

        final FeatureRegistry registry = new FeatureRegistry(plugin, mock(CommandLoader.class), services);
        registry.enable(Map.of(First.class, () -> feature));

        verify(achievementManager).addObject(key, achievement, plugin);
        assertTrue(registry.registeredTypes().contains(loader.getClass()));
    }

    @Test
    void aFeatureForAPluginThatIsNotInstalledIsNeverBuilt() {
        MockBukkit.mock();
        try {
            final AtomicInteger built = new AtomicInteger();
            final FeatureRegistry registry = new FeatureRegistry(plugin, mock(CommandLoader.class), services);

            registry.enable(Map.of(ForMissingPlugin.class, () -> {
                built.incrementAndGet();
                return new Feature() {
                };
            }));

            assertEquals(0, built.get());
            verify(plugin).recordEnabledFeatures(0);
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void anAbstractFeatureKeyIsSkipped() {
        final AtomicInteger built = new AtomicInteger();

        new FeatureRegistry(plugin, mock(CommandLoader.class), services).enable(Map.of(AbstractKey.class, () -> {
            built.incrementAndGet();
            return new Feature() {
            };
        }));

        assertEquals(0, built.get());
    }

    @Test
    void disablingStopsEveryEnabledFeatureOnce() {
        final AtomicInteger disabled = new AtomicInteger();
        final Feature feature = new Feature() {
            @Override
            public void disable() {
                disabled.incrementAndGet();
            }
        };
        final Map<Class<?>, Provider<Feature>> features = new LinkedHashMap<>();
        features.put(First.class, () -> feature);
        features.put(Second.class, () -> feature);
        final FeatureRegistry registry = new FeatureRegistry(plugin, mock(CommandLoader.class), services);
        registry.enable(features);

        registry.disable();
        registry.disable();

        assertEquals(2, disabled.get());
        verify(plugin).recordEnabledFeatures(2);
    }

    @Test
    void eachFeaturesCommandsGoToTheCommandLoader() {
        final Command command = mock(Command.class);
        when(command.getSubCommands()).thenReturn(List.of());
        final CommandLoader loader = mock(CommandLoader.class);
        final Feature feature = new Feature() {
            @Override
            public Collection<Command> commands() {
                return List.of(command);
            }
        };

        new FeatureRegistry(plugin, loader, services).enable(Map.of(First.class, () -> feature));

        verify(loader).load(command);
    }

    private static final class First {
    }

    private static final class Second {
    }

    @PluginAdapter("NotInstalled")
    private static final class ForMissingPlugin {
    }

    private abstract static class AbstractKey {
    }

}
