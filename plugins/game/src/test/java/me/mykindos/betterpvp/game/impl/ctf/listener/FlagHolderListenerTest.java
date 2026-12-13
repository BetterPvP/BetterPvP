package me.mykindos.betterpvp.game.impl.ctf.listener;

import me.mykindos.betterpvp.champions.champions.npc.KitSelectorUseEvent;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStartSpectatingEvent;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.module.powerup.ParticipantPowerupEvent;
import me.mykindos.betterpvp.game.impl.ctf.controller.GameController;
import me.mykindos.betterpvp.game.impl.ctf.model.Flag;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashSet;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What carrying a flag stops: no skills, no kit changes and no powerups while carrying. A carrier who dies, quits or
 * starts spectating drops it, and the flag starts back a second sooner.
 */
@DisplayName("A flag carrier")
class FlagHolderListenerTest {

    private final GameController controller = mock(GameController.class);
    private final StatManager stats = mock(StatManager.class);
    private final Flag flag = mock(Flag.class);
    private ServerMock server;
    private PlayerMock carrier;
    private PlayerMock other;
    private FlagHolderListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("arena");
        carrier = server.addPlayer();
        other = server.addPlayer();
        when(flag.getHolder()).thenReturn(carrier);
        when(flag.getReturnCountdown()).thenReturn(Flag.RETURN_COUNTDOWN);
        when(controller.getFlags()).thenReturn(Map.of(new Team(TeamProperties.defaultBlue(4), new HashSet<>()), flag));
        listener = new FlagHolderListener(stats, controller);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("can't use a skill, change kit or take a powerup, but anyone else can")
    void carryingStopsSkillsKitsAndPowerups() {
        final PlayerUseSkillEvent skill = mock(PlayerUseSkillEvent.class);
        when(skill.getPlayer()).thenReturn(carrier);
        final KitSelectorUseEvent kit = mock(KitSelectorUseEvent.class);
        when(kit.getPlayer()).thenReturn(carrier);
        final ParticipantPowerupEvent powerup = mock(ParticipantPowerupEvent.class);
        when(powerup.getPlayer()).thenReturn(carrier);
        final PlayerUseSkillEvent otherSkill = mock(PlayerUseSkillEvent.class);
        when(otherSkill.getPlayer()).thenReturn(other);

        listener.onPlayerUseSkill(skill);
        listener.onSelector(kit);
        listener.onPowerup(powerup);
        listener.onPlayerUseSkill(otherSkill);

        verify(skill).setCancelled(true);
        verify(kit).setCancelled(true);
        verify(powerup).setCancelled(true);
        verify(otherSkill, never()).setCancelled(true);
    }

    @Test
    @DisplayName("drops the flag where they fall, and it starts back a second sooner")
    void dyingDropsIt() {
        listener.onPlayerDeath(death(carrier, other));

        verify(flag).drop(carrier.getLocation());
        verify(flag).setReturnCountdown(Flag.RETURN_COUNTDOWN - 1);
    }

    @Test
    @DisplayName("quitting or starting to spectate drops the flag too")
    void quittingOrSpectatingDropsIt() {
        listener.onQuit(new PlayerQuitEvent(carrier, (Component) null,
                PlayerQuitEvent.QuitReason.DISCONNECTED));
        listener.onSpectate(new ParticipantStartSpectatingEvent(carrier, null));

        verify(flag, times(2)).drop(any(Location.class));
    }

    @Test
    @DisplayName("a carrier's death counts as a carrier death, and the killer's as a carrier kill")
    void aCarrierDeathCountsForBoth() {
        listener.onPlayerDeath(death(carrier, other));

        verify(stats).incrementGameMapStat(eq(carrier.getUniqueId()), any(), eq(1L));
        verify(stats).incrementGameMapStat(eq(other.getUniqueId()), any(), eq(1L));
    }

    @Test
    @Disabled("CLANS-231: every death and kill in Capture the Flag counts as a flag carrier's")
    @DisplayName("a death without a flag counts no carrier stats")
    void aDeathWithoutAFlagCountsNothing() {
        listener.onPlayerDeath(death(other, carrier));

        verify(stats, never()).incrementGameMapStat(any(), any(), anyLong());
    }

    private CustomDeathEvent death(PlayerMock killed, PlayerMock killer) {
        final CustomDeathEvent event = mock(CustomDeathEvent.class);
        when(event.getKilled()).thenReturn(killed);
        when(event.getKiller()).thenReturn(killer);
        return event;
    }

}
