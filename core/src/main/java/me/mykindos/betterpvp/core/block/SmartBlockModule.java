package me.mykindos.betterpvp.core.block;

import dagger.Binds;
import dagger.Module;
import me.mykindos.betterpvp.core.block.custom.PackSmartBlockFactory;
import me.mykindos.betterpvp.core.block.custom.PackSmartBlockInteractionService;
import me.mykindos.betterpvp.core.block.data.storage.DatabaseSmartBlockDataStorage;
import me.mykindos.betterpvp.core.block.data.storage.SmartBlockDataStorage;

/**
 * Smart blocks are drawn with the resource pack's note block states, and their data is kept in the database.
 */
@Module
public interface SmartBlockModule {

    @Binds
    SmartBlockFactory factory(PackSmartBlockFactory factory);

    @Binds
    SmartBlockInteractionService interactions(PackSmartBlockInteractionService interactions);

    @Binds
    SmartBlockDataStorage storage(DatabaseSmartBlockDataStorage storage);

}
