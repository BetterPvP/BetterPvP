package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;
import java.util.function.Supplier;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.purity.distribution.PurityDistributionRegistry;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveRegistry;
import me.mykindos.betterpvp.core.world.site.Presence;

/**
 * {@link GuiceOwnedServices} answered from core's Guice injector. Core builds this before the injector exists, so
 * each service is looked up when it is first asked for.
 */
public final class GuiceCoreServices implements GuiceOwnedServices {

    private final Supplier<Injector> injector;

    public GuiceCoreServices(Supplier<Injector> injector) {
        this.injector = injector;
    }

    @Override
    public AnvilRecipeRegistry anvilRecipeRegistry() {
        return guice().getInstance(AnvilRecipeRegistry.class);
    }

    @Override
    public ImbuementRecipeRegistry imbuementRecipeRegistry() {
        return guice().getInstance(ImbuementRecipeRegistry.class);
    }

    @Override
    public Presence presence() {
        return guice().getInstance(Presence.class);
    }

    @Override
    public PurityDistributionRegistry purityDistributionRegistry() {
        return guice().getInstance(PurityDistributionRegistry.class);
    }

    @Override
    public QuestPrimitiveRegistry questPrimitiveRegistry() {
        return guice().getInstance(QuestPrimitiveRegistry.class);
    }

    @Override
    public SmartBlockFactory smartBlockFactory() {
        return guice().getInstance(SmartBlockFactory.class);
    }

    private Injector guice() {
        final Injector guice = injector.get();
        if (guice == null) {
            throw new IllegalStateException("A Guice-built core service was asked for before core's injector exists");
        }
        return guice;
    }

}
