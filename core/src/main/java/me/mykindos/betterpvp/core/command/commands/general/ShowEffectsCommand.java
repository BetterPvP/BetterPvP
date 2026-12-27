package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Lists the executor's active effects with their time left.
 */
@Singleton
public class ShowEffectsCommand extends BrigadierCommand {

    private final EffectManager effectManager;

    @Inject
    public ShowEffectsCommand(ClientManager clientManager, EffectManager effectManager) {
        super(clientManager, "showeffects", "core.command.show-effects.description");
        this.effectManager = effectManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Optional<ConcurrentHashMap<String, List<Effect>>> effects = effectManager.getObject(player.getUniqueId().toString());
        if (effects.isEmpty()) {
            UtilMessage.message(player, "core.prefix.effects", "core.command.showeffects.none");
            return;
        }
        effects.get().values().forEach(effectList -> effectList.forEach(effect ->
                UtilMessage.message(player, "core.prefix.effects", "core.command.showeffects.entry",
                        Component.text(effect.getEffectType().getName() + " " + effect.getAmplifier(), NamedTextColor.WHITE),
                        Component.text(UtilTime.getTime(effect.getRemainingDuration(), 1), NamedTextColor.GREEN))));
    }
}
