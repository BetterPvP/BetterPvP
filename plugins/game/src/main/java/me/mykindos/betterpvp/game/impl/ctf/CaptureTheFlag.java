package me.mykindos.betterpvp.game.impl.ctf;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.framework.TeamGame;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamColorProvider;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.model.team.TeamSpawnPointProvider;
import me.mykindos.betterpvp.game.impl.ctf.controller.GameController;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;
import net.kyori.adventure.text.Component;

import java.time.Duration;
import java.util.List;

public class CaptureTheFlag extends TeamGame<CTFConfiguration> {

    private final CtfMatch.Factory matches;

    public CaptureTheFlag(CtfMatch.Factory matches, Provider<PlayerListManager> playerListManager, ClientManager clientManager) {
        super(CTFConfiguration.builder()
                .spawnPointProvider(new TeamSpawnPointProvider())
                .playerColorProvider(new TeamColorProvider())
                .teamProperty(TeamProperties.defaultBlue(10))
                .teamProperty(TeamProperties.defaultRed(10))
                .allowOversizedTeams(false)
                .allowLateJoins(true)
                .name("Capture The Flag")
                .abbreviation("CTF")
                .requiredPlayers(8)
                .maxPlayers(20)
                .respawns(true)
                .respawnTimer(10.0)
                .duration(Duration.ofMinutes(13L))
                .suddenDeathDuration(Duration.ofMinutes(3))
                .scoreToWin(5)
                .maxImbalance(1)
                .durationBeforeAutoBalance(Duration.ofSeconds(999))
                .autoBalanceOnDeath(false)
                .forceBalance(true)
                .build(), playerListManager, clientManager);
        this.matches = matches;
    }

    @Override
    protected CtfMatch createMatch() {
        final CtfMatch match = matches.create(this);
        match.inject(getConfiguration());
        return match;
    }

    @Override
    protected CtfMatch match() {
        return (CtfMatch) super.match();
    }

    @Override
    public void setup() {
        match().gameController().setup();
        match().suddenDeathTimer().run();
        match().powerupManager().setup();
    }

    @Override
    public void tearDown() {
        match().gameController().tearDown();
        match().suddenDeathTimer().cancel();
        match().powerupManager().tearDown();
    }

    @Override
    public boolean attemptGracefulEnding() {
        if (super.attemptGracefulEnding()) {
            return true;
        }

        final GameController gameController = match().gameController();
        if (gameController.isSuddenDeath()) {
            final List<Team> winners = getParticipants().stream()
                    .filter(team -> team.getParticipants().stream().anyMatch(Participant::isAlive))
                    .toList();

            if (winners.size() == 1) {
                setWinners(winners);
                return true;
            }
        }

        return false;
    }

    @Override
    public void forceEnd() {
        super.forceEnd();

        // Get the highest scoring team
        final GameController gameController = match().gameController();
        final List<Team> winners = getParticipants().stream()
                .filter(team -> team.getParticipants().stream().anyMatch(Participant::isAlive))
                .sorted((team1, team2) -> {
                    int score1 = gameController.getCaptures().getOrDefault(team1, 0);
                    int score2 = gameController.getCaptures().getOrDefault(team2, 0);
                    return Integer.compare(score2, score1);
                })
                .toList();

        if (!winners.isEmpty()) {
            setWinners(List.of(winners.getFirst()));
        } else {
            setWinners(List.of());
        }
    }

    @Override
    public Component getDescription() {
        CTFConfiguration configuration = getConfiguration();
        int captures = configuration.getScoreToWinAttribute().getValue();
        Duration deltaDuration = configuration.getGameDurationAttribute().getValue().minus(configuration.getSuddenDeathDurationAttribute().getValue());
        String time = configuration.getGameDurationAttribute().formatValue(deltaDuration);
        return Component.text("Capture The Opponent's Flag").appendNewline()
                .append(Component.text("First team to " + captures + " Captures")).appendNewline()
                .append(Component.text("Or with the most Captures after " + time + " wins").appendNewline()
                .append(Component.text("If scores are tied, no more respawns! Last team alive or first team to capture wins!")));
    }
}
