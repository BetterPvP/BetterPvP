package me.mykindos.betterpvp.game.framework.model.team;

import me.mykindos.betterpvp.game.framework.TeamGame;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;

public interface TeamBalancerProvider {
    /**
     * Balances teams by moving players between teams to ensure they are evenly distributed
     * @param teamGame The team game to balance
     * @param playerController Who is playing and who is spectating
     */
    void balanceTeams(TeamGame<?> teamGame, PlayerController playerController);

    /**
     * Returns true if the teams are balanced,
     *
     * @param teamGame the {@link TeamGame} to check
     * @param playerController Who is playing and who is spectating
     * @return {@code true} if teams are balanced, {@code false} otherwise
     */
    boolean isBalanced(TeamGame<?> teamGame, PlayerController playerController);

}
