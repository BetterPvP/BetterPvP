package me.mykindos.betterpvp.champions;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.item.augment.AugmentResolver;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentRegistry;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.UnidentifiedAugments;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;
import java.util.Set;

/**
 * Champions' real graph, built from {@link ChampionsModule} as {@link ChampionsComponent} is, that also hands out the
 * multibound sets a test checks as a whole and the augment services tests reach into. The plugin never needs these
 * outside the graph, so its own component doesn't expose them.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ChampionsModule.class)
public interface ChampionsBindingsComponent {

    Map<Class<?>, Provider<Feature>> features();

    ChampionsSkillManager skillManager();

    SkillAugmentRegistry skillAugmentRegistry();

    AugmentResolver augmentResolver();

    UnidentifiedAugments unidentifiedAugments();

    /** Every augment the classes and {@code GenericAugments} contribute, as bound. */
    Set<SkillAugment> skillAugments();

    /** Every behaviour override augment's behaviour, as bound. */
    Set<SkillOverride> skillOverrides();

    /** Every skill's own behaviour on the interaction system, as bound. */
    Set<SkillInteraction<?>> skillInteractions();

    @Component.Factory
    interface Factory {
        ChampionsBindingsComponent create(@BindsInstance Champions plugin, CoreServices core);
    }
}
