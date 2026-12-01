package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.Multibinds;
import me.mykindos.betterpvp.core.effects.EffectsFeature;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTaggingFeature;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacksFeature;
import me.mykindos.betterpvp.core.framework.delayedactions.DelayedActionsFeature;
import me.mykindos.betterpvp.core.framework.display.DisplayEditingFeature;
import me.mykindos.betterpvp.core.framework.economy.CoinsFeature;
import me.mykindos.betterpvp.core.framework.inviting.InvitesFeature;
import me.mykindos.betterpvp.core.framework.patch.RecipeBookPatchFeature;
import me.mykindos.betterpvp.core.framework.statusbar.StatusBarFeature;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesFeature;
import me.mykindos.betterpvp.core.item.impl.ItemsFeature;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBoxFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonballsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.loader.CannonWorldFeature;
import me.mykindos.betterpvp.core.tips.TipsFeature;

import java.util.Map;

/**
 * Core's features, each put into the map with {@code @Binds @IntoMap @ClassKey}, as in the plugins. Core's classpath
 * scans skip whatever these features register, so an area of core moves here without registering anything twice.
 */
@Module
interface CoreFeaturesModule {

    @Multibinds
    Map<Class<?>, Feature> features();

    @Binds
    @IntoMap
    @ClassKey(BlockTaggingFeature.class)
    Feature blockTagging(BlockTaggingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BuildersBoxFeature.class)
    Feature buildersBox(BuildersBoxFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonballsFeature.class)
    Feature cannonballs(CannonballsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonsFeature.class)
    Feature cannons(CannonsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonWorldFeature.class)
    Feature cannonWorld(CannonWorldFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ChatCallbacksFeature.class)
    Feature chatCallbacks(ChatCallbacksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CoinsFeature.class)
    Feature coins(CoinsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DelayedActionsFeature.class)
    Feature delayedActions(DelayedActionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DisplayEditingFeature.class)
    Feature displayEditing(DisplayEditingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EffectsFeature.class)
    Feature effects(EffectsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(InvitesFeature.class)
    Feature invites(InvitesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemsFeature.class)
    Feature items(ItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(RecipeBookPatchFeature.class)
    Feature recipeBookPatch(RecipeBookPatchFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SocketablesFeature.class)
    Feature socketables(SocketablesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(StatusBarFeature.class)
    Feature statusBar(StatusBarFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TipsFeature.class)
    Feature tips(TipsFeature feature);

}
