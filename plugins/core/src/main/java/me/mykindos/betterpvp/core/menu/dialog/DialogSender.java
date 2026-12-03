package me.mykindos.betterpvp.core.menu.dialog;

import org.bukkit.entity.Player;

/**
 * Shows compiled dialogs to players.
 */
public interface DialogSender {

    void show(Player player, CompiledDialog dialog);

    void close(Player player);
}
