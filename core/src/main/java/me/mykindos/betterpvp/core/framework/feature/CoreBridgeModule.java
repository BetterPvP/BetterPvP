package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;

/**
 * Puts the services {@link CoreComponent} builds into Guice, so a class Guice still builds gets core's one instance
 * of each instead of making its own. A service that moves to Dagger is bound here, in alphabetical order.
 * <p>
 * Each binding asks the component when Guice first needs it, because a moved service may depend on one Guice
 * builds, and Guice's injector does not exist yet while this module is installed.
 */
public final class CoreBridgeModule extends AbstractModule {

    private final CoreComponent component;

    public CoreBridgeModule(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        bind(CommandManager.class).toProvider(component::commandManager);
        bind(CutsceneRegistry.class).toProvider(component::cutsceneRegistry);
        bind(EffectManager.class).toProvider(component::effectManager);
        bind(ItemAccessService.class).toProvider(component::itemAccessService);
        bind(LeaderboardManager.class).toProvider(component::leaderboardManager);
        bind(QuestPrimitiveHandlers.class).toProvider(component::questPrimitiveHandlers);
        bind(RecipeRegistries.class).toProvider(component::recipeRegistries);
        bind(SceneInteractionRegistry.class).toProvider(component::sceneInteractionRegistry);
        bind(SceneObjectFactoryManager.class).toProvider(component::sceneObjectFactoryManager);
        bind(ScopeResolver.class).toProvider(component::scopeResolver);
        bind(ThrowableHandler.class).toProvider(component::throwableHandler);
        bind(TipManager.class).toProvider(component::tipManager);
        bind(ZoneManager.class).toProvider(component::zoneManager);
    }

}
