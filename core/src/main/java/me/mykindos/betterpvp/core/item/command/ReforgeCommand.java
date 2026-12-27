package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.reforging.GuiReforge;
import org.bukkit.entity.Player;

/**
 * {@code /reforge} opens the reforge menu.
 */
@Singleton
public class ReforgeCommand extends BrigadierCommand {

    private final ItemFactory itemFactory;
    private final PurityReforgeBiasRegistry biasRegistry;

    @Inject
    public ReforgeCommand(ClientManager clientManager, ItemFactory itemFactory, PurityReforgeBiasRegistry biasRegistry) {
        super(clientManager, "reforge", "core.command.reforge.description");
        this.itemFactory = itemFactory;
        this.biasRegistry = biasRegistry;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new GuiReforge(player, itemFactory, biasRegistry).show(player);
    }
}
