package me.mykindos.betterpvp.game.framework.model.attribute;

import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.event.PreGameChangeEvent;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.AllowLateJoinsAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.GameDurationAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.MaxPlayersAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.RequiredPlayersAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.RespawnTimerAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.RespawnsAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartPausedAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartingCountdownAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.AllowOversizedTeamsAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.AutoBalanceOnDeathAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.DurationBeforeAutoBalanceAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.ForceBalanceAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.MaxImbalanceAttribute;
import me.mykindos.betterpvp.game.impl.ctf.model.attribute.ScoreToWinAttribute;
import me.mykindos.betterpvp.game.impl.ctf.model.attribute.SuddenDeathDurationAttribute;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.CapturePointScoreAttribute;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.GemScoreAttribute;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.KillScoreAttribute;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.SecondsToCaptureAttribute;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Constructor;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * What every game attribute an admin sets by command promises: a key of its own, a default it accepts, text it reads
 * back as the value, garbage it refuses, and the limit below which a value is refused with a reason.
 */
@DisplayName("Every game attribute")
class GameAttributeContractTest {

    /**
     * One attribute: text an admin types and the value it means, how that value prints, and the first value past its
     * limit, or null when every value of its type is allowed.
     */
    private static final class Case {

        private final Class<? extends GameAttribute<?>> type;
        private final String typed;
        private final Object value;
        private final String printed;
        private final Object refused;

        private Case(Class<? extends GameAttribute<?>> type, String typed, Object value, String printed, Object refused) {
            this.type = type;
            this.typed = typed;
            this.value = value;
            this.printed = printed;
            this.refused = refused;
        }

        Class<? extends GameAttribute<?>> type() {
            return type;
        }

        String typed() {
            return typed;
        }

        Object value() {
            return value;
        }

        String printed() {
            return printed;
        }

        Object refused() {
            return refused;
        }

        @Override
        public String toString() {
            return type.getSimpleName();
        }
    }

    static Stream<Case> attributes() {
        return Stream.of(
                new Case(AllowLateJoinsAttribute.class, "FALSE", false, "false", null),
                new Case(RespawnsAttribute.class, "false", false, "false", null),
                new Case(StartPausedAttribute.class, "True", true, "true", null),
                new Case(AllowOversizedTeamsAttribute.class, "false", false, "false", null),
                new Case(AutoBalanceOnDeathAttribute.class, "true", true, "true", null),
                new Case(ForceBalanceAttribute.class, "false", false, "false", null),
                new Case(MaxPlayersAttribute.class, "12", 12, "12", 0),
                new Case(RequiredPlayersAttribute.class, "4", 4, "4", 0),
                new Case(ScoreToWinAttribute.class, "3", 3, "3", 0),
                // Domination's has the same simple name as Capture the Flag's
                new Case(me.mykindos.betterpvp.game.impl.domination.model.attribute.ScoreToWinAttribute.class,
                        "5000", 5000, "5000", 0),
                new Case(MaxImbalanceAttribute.class, "0", 0, "0", -1),
                new Case(CapturePointScoreAttribute.class, "0", 0, "0", -1),
                new Case(GemScoreAttribute.class, "100", 100, "100", -1),
                new Case(KillScoreAttribute.class, "25", 25, "25", -1),
                new Case(GameDurationAttribute.class, "5", Duration.ofMinutes(5), "5 minutes", Duration.ZERO),
                new Case(SuddenDeathDurationAttribute.class, "2", Duration.ofMinutes(2), "2 minutes", Duration.ZERO),
                new Case(StartingCountdownAttribute.class, "45", Duration.ofSeconds(45), "45 seconds", Duration.ZERO),
                new Case(DurationBeforeAutoBalanceAttribute.class, "15", Duration.ofSeconds(15), "15 seconds",
                        Duration.ofSeconds(-1)),
                new Case(RespawnTimerAttribute.class, "2.5", 2.5, "2.5 seconds", 0.0),
                new Case(SecondsToCaptureAttribute.class, "7.5", 7.5f, "7.5 seconds", 0f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("attributes")
    @DisplayName("reads what an admin types, prints it back, accepts its default and refuses garbage")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void readsWhatIsTypedAndRefusesGarbage(Case value) throws Exception {
        final GameAttribute attribute = create(value.type());

        assertTrue(attribute.isValidValue(attribute.getValue()), "its default is refused");
        assertEquals(value.value(), attribute.parseValue(value.typed()));
        assertTrue(attribute.isValidValue(value.value()));
        assertEquals(value.printed(), attribute.formatValue(value.value()));
        assertNull(attribute.parseValue("lots"), "garbage reads as a value");
        assertFalse(attribute.getInvalidValueMessage("lots").isBlank());
        final CommandSender admin = mock(CommandSender.class);
        assertTrue(attribute.canSet(admin));
        assertTrue(attribute.canGet(admin));
        assertFalse(attribute.getCannotSetMessage().isBlank());
        assertFalse(attribute.getCannotGetMessage().isBlank());
        if (!attribute.getPossibleValues().isEmpty()) {
            assertTrue(attribute.getPossibleValues().contains(attribute.getValue()), "its default is not offered");
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("attributes")
    @DisplayName("refuses the first value past its limit")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void refusesTheFirstValuePastItsLimit(Case value) throws Exception {
        final GameAttribute attribute = create(value.type());

        if (value.refused() == null) {
            assertEquals(Set.of(true, false), Set.copyOf(attribute.getPossibleValues()), "a flag offers both values");
            return;
        }
        assertFalse(attribute.isValidValue(value.refused()), value.refused() + " is allowed");
    }

    @Test
    @DisplayName("each has a key of its own")
    void keysAreUnique() throws Exception {
        final Set<String> keys = new HashSet<>();
        for (Case value : attributes().toList()) {
            final String key = create(value.type()).getKey().toLowerCase(Locale.ROOT);
            assertFalse(key.isBlank());
            assertTrue(keys.add(key), "two attributes share " + key);
        }
    }

    @Test
    @DisplayName("a change is announced only when the value really changes, and a reset restores the default silently")
    void changesAreAnnouncedOnce() throws Exception {
        final MaxPlayersAttribute players = (MaxPlayersAttribute) create(MaxPlayersAttribute.class);
        final List<String> heard = new ArrayList<>();
        players.addChangeListener((old, now) -> heard.add(old + "->" + now));

        assertTrue(players.setValue(20));
        assertTrue(players.setValue(20));
        assertTrue(players.resetToDefault());
        players.setDefaultValue(30);
        players.resetToDefault();

        assertEquals(List.of("16->20"), heard);
        assertEquals(30, players.getValue());
    }

    @Test
    @DisplayName("the manager finds attributes whatever their case, and drops the bound ones when the game changes")
    void boundAttributesLastOneGame() throws Exception {
        final GameAttributeManager manager = new GameAttributeManager(mock(ServerController.class));
        final StartPausedAttribute paused = (StartPausedAttribute) create(StartPausedAttribute.class);
        final MaxPlayersAttribute players = (MaxPlayersAttribute) create(MaxPlayersAttribute.class);
        manager.registerAttribute(paused);
        manager.registerAttribute(players);

        assertSame(players, manager.getAttribute("GAME.MAX-PLAYERS"));
        assertNull(manager.getAttribute("game.unknown"));

        manager.onGameChange(new PreGameChangeEvent(null, null));

        assertSame(paused, manager.getAttribute("game.start-paused"), "a global attribute outlives the game");
        assertNull(manager.getAttribute("game.max-players"), "a bound attribute belongs to one game");
        assertEquals(1, manager.getAttributes().size());
    }

    private static GameAttribute<?> create(Class<? extends GameAttribute<?>> type) throws Exception {
        final Constructor<? extends GameAttribute<?>> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        final GameAttribute<?> attribute = constructor.newInstance();
        assertNotNull(attribute);
        return attribute;
    }
}
