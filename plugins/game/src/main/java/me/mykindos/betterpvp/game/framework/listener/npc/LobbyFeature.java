package me.mykindos.betterpvp.game.framework.listener.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.game.framework.listener.GameSidebarListener;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;

/**
 * The kit and team selectors in the waiting lobby, the sidebar and the tab list.
 */
public final class LobbyFeature extends BaseFeature {

    @Inject
    LobbyFeature(KitSelectorListener kitSelectorListener,
            TeamSelectorListener teamSelectorListener,
            GameSidebarListener gameSidebarListener,
            PlayerListManager playerListManager) {
        listen(kitSelectorListener, teamSelectorListener, gameSidebarListener, playerListManager);
    }

}
