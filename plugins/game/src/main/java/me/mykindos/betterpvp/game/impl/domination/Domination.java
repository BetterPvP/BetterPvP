package me.mykindos.betterpvp.game.impl.domination;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.framework.TeamGame;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamColorProvider;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.model.team.TeamSpawnPointProvider;
import me.mykindos.betterpvp.game.impl.domination.controller.GameController;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import me.mykindos.betterpvp.game.impl.domination.model.Gem;
import net.kyori.adventure.text.Component;

import java.time.Duration;
import java.util.List;

public class Domination extends TeamGame<DominationConfiguration> {

    private final DominationMatch.Factory matches;

    public Domination(DominationMatch.Factory matches, Provider<PlayerListManager> playerListManager, ClientManager clientManager) {
        super(DominationConfiguration.builder()
                .spawnPointProvider(new TeamSpawnPointProvider())
                .playerColorProvider(new TeamColorProvider())
                .teamProperty(TeamProperties.defaultBlue(10))
                .teamProperty(TeamProperties.defaultRed(10))
                .allowOversizedTeams(false)
                .allowLateJoins(true)
                .name("Domination")
                .abbreviation("DOM")
                .requiredPlayers(8)
                .maxPlayers(20)
                .scoreToWin(10_000)
                .capturePointScore(8)
                .killScore(50)
                .gemScore(200)
                .secondsToCapture(10f)
                .respawnTimer(10.0)
                .duration(Duration.ofMinutes(10L))
                .maxImbalance(1)
                .durationBeforeAutoBalance(Duration.ofSeconds(999))
                .autoBalanceOnDeath(false)
                .forceBalance(true)
                .build(), playerListManager, clientManager);
        this.matches = matches;
    }

    @Override
    protected DominationMatch createMatch() {
        final DominationMatch match = matches.create(this);
        match.inject(getConfiguration());
        return match;
    }

    @Override
    protected DominationMatch match() {
        return (DominationMatch) super.match();
    }

    @Override
    public void setup() {
        final DominationMatch match = match();
        final GameController gameController = match.gameController();
        gameController.setup();
        match.powerupManager().registerPowerupType("gem", region -> new Gem(region.getLocation(), match.plugin(),
                gameController, this, match.statManager()));
        match.powerupManager().setup();
    }

    @Override
    public void tearDown() {
        match().powerupManager().tearDown();
        match().gameController().tearDown();
    }

    @Override
    public void forceEnd() {
        super.forceEnd();

        // Get the highest scoring team
        final GameController gameController = match().gameController();
        final List<Team> winners = getParticipants().stream()
                .filter(team -> team.getParticipants().stream().anyMatch(Participant::isAlive))
                .sorted((team1, team2) -> {
                    int score1 = gameController.getScores().getOrDefault(team1, 0);
                    int score2 = gameController.getScores().getOrDefault(team2, 0);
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
        DominationConfiguration configuration = getConfiguration();
        int gemScore = configuration.getGemScoreAttribute().getValue();
        int killScore = configuration.getKillScoreAttribute().getValue();
        int winScore = configuration.getScoreToWinAttribute().getValue();
        return Component.text("Capture Beacons for Points").appendNewline()
                .append(Component.text("+" + gemScore + " Points for Gem Powerups")).appendNewline()
                .append(Component.text("+" + killScore + " Points for Kills")).appendNewline()
                .append(Component.text("First team to " + winScore + " Points wins"));
    }
}
