package me.mykindos.betterpvp.champions.item;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.actor.PlayerInteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Every ability on a Champions weapon or legend can be used by a player holding it, and the effects it leaves running
 * play out over the next seconds, without failing.
 */
class ItemAbilitiesFlowTest {

    private PluginHarness<Champions, ChampionsComponent> harness;
    private PlayerMock player;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        // Abilities check whether the player is in water, wear down the item they use and trace what they pass through
        MockBukkitGaps.fillEntityGaps();
        harness = ChampionsHarness.boot(WeaponsFeature.class, LegendsFeature.class);
        // Enough energy for every ability
        final EnergyService energy = harness.getServices().energyService();
        when(energy.getEnergy(any())).thenReturn(1_000.0);
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        world = harness.getServer().addSimpleWorld("arena");
        player = harness.join("Champion");
        player.teleport(new Location(world, 0, 64, 0));
        // Something to hit, in front of the player
        harness.join("Target").teleport(new Location(world, 0, 64, 3));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void everyAbilityRunsForAPlayerHoldingItsItem() {
        final Map<String, Throwable> failures = new LinkedHashMap<>();
        final List<Runnable> updaters = everyTickUpdates();
        int used = 0;
        for (BaseItem item : harness.getServices().itemRegistry().getItems().values()) {
            final List<Interaction> abilities = abilities(item);
            if (abilities.isEmpty()) {
                continue;
            }
            final ItemInstance instance = harness.getServices().itemFactory().create(item);
            final ItemStack stack = instance.createItemStack();
            player.getInventory().setItemInMainHand(stack);
            for (Interaction ability : abilities) {
                final String name = item.getClass().getSimpleName() + " " + ability.getName();
                try {
                    ability.execute(actor(), started(), instance, stack);
                    for (int tick = 0; tick < 60; tick++) {
                        harness.tick();
                        updaters.forEach(Runnable::run);
                    }
                    used++;
                } catch (RuntimeException | Error e) {
                    if (!isNewerPaperApi(e)) {
                        failures.put(name, e);
                    }
                }
            }
        }

        assertTrue(used > 10, "the weapons and legends have abilities, " + used + " used");
        assertEquals(Map.of(), failures);
    }

    /**
     * The every-tick {@link UpdateEvent} methods of the features' listeners and items, which move what abilities leave
     * running, such as novas and cascades. The server's update loop calls them, and a test server has none.
     */
    private List<Runnable> everyTickUpdates() {
        final List<Object> owners = new ArrayList<>();
        for (Class<?> featureType : List.of(WeaponsFeature.class, LegendsFeature.class)) {
            final Feature feature = harness.getComponent().features().get(featureType).get();
            owners.addAll(feature.listeners());
            owners.addAll(feature.content().getItems());
        }
        final List<Runnable> updaters = new ArrayList<>();
        for (Object owner : owners) {
            for (Method method : owner.getClass().getDeclaredMethods()) {
                final UpdateEvent update = method.getAnnotation(UpdateEvent.class);
                if (update == null || update.delay() > 50 || method.getParameterCount() != 0) {
                    continue;
                }
                method.setAccessible(true);
                updaters.add(() -> {
                    try {
                        method.invoke(owner);
                    } catch (InvocationTargetException e) {
                        if (!isNewerPaperApi(e.getCause())) {
                            throw new IllegalStateException(method + " failed", e.getCause());
                        }
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                });
            }
        }
        return updaters;
    }

    /**
     * Tests run on the Paper API MockBukkit supports, which is older than the one Champions builds against, so an ability
     * that calls a newer method, such as {@code ParticleBuilder#speed(double)}, stops there on a test server only.
     */
    private static boolean isNewerPaperApi(Throwable failure) {
        return failure instanceof NoSuchMethodError missing && missing.getMessage().contains("com.destroystokyo.paper.");
    }

    /** A context as the interaction pipeline hands an ability, with its execution started. */
    private static InteractionContext started() {
        final InteractionContext context = new InteractionContext();
        context.startExecution();
        return context;
    }

    private PlayerInteractionActor actor() {
        return new PlayerInteractionActor(player, harness.client(player), harness.getServices().energyService(),
                harness.getServices().effectManager());
    }

    /** Every interaction on the item, its roots and whatever they chain into. */
    private static List<Interaction> abilities(BaseItem item) {
        final List<Interaction> found = new ArrayList<>();
        item.getComponent(InteractionContainerComponent.class).ifPresent(container ->
                container.getChain().getRoots().forEach(root -> collect(root, found)));
        return found;
    }

    private static void collect(InteractionChainNode node, List<Interaction> found) {
        if (!found.contains(node.getInteraction())) {
            found.add(node.getInteraction());
        }
        node.getChildren().forEach(child -> collect(child, found));
    }
}
