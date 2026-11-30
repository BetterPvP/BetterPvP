package me.mykindos.betterpvp.game.framework;

import com.google.common.base.Preconditions;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.game.framework.configuration.GenericGameConfiguration;
import me.mykindos.betterpvp.game.framework.model.Lifecycled;
import me.mykindos.betterpvp.game.framework.match.Match;
import me.mykindos.betterpvp.game.framework.model.stats.GameInfo;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Represents a game on the network.
 *
 * @param <C> The configuration of this game.
 * @param <W> The winner type of this game.
 */
public abstract sealed class AbstractGame<C extends GenericGameConfiguration, W extends Audience> implements Lifecycled permits TeamGame {


    @Getter
    private final C configuration;

    private Match match;

    @Setter @Getter
    private List<W> winners = new ArrayList<>();

    @Getter @Setter
    protected GameInfo gameInfo;

    protected AbstractGame(C configuration) {
        this.configuration = configuration;
    }

    /**
     * Builds the objects of this game's next match.
     */
    protected abstract Match createMatch();

    void startMatch() {
        // The game object is reused, so the last match's winners must not carry over to a match nobody scores in
        winners = new ArrayList<>();
        match = createMatch();
    }

    void endMatch() {
        match = null;
    }

    /**
     * The objects of the match being played, from when the game is chosen until the next game is.
     */
    protected Match match() {
        Preconditions.checkState(match != null, "%s has no match running", getClass().getSimpleName());
        return match;
    }

    /**
     * @return The description of this game.
     */
    public abstract Component getDescription();

    @Override
    public void setup() {
        // Default implementation
    }

    @Override
    public void tearDown() {
        // Default implementation
    }

    /**
     * Checks if the game has a winner based on current conditions.
     * Each game implementation should override this to determine its own win conditions.
     * <p>
     * This method is called every time an important event occurs in the game, like a player
     * leaving or dying.
     *
     * @return true if win conditions met and the game should end, false otherwise
     */
    public abstract boolean attemptGracefulEnding();

    /**
     * Forcefully declares the given winners.
     */
    public abstract void forceEnd();

    /**
     * Retrieves all participants in the game.
     *
     * @return A set containing all participants of type {@code W}.
     */
    public abstract Set<W> getParticipants();

    /**
     * @return The description of the winner.
     */
    public abstract Component getWinnerDescription();

}