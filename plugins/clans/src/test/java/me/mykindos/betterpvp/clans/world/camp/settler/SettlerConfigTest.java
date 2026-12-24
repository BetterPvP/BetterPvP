package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The PRD's wage and morale numbers, as the shipped settlers.yml gives them. */
class SettlerConfigTest {

    private final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
    private SettlerConfig config;

    @BeforeEach
    void setUp() throws Exception {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                getClass().getResourceAsStream("/configs/settlers.yml")), StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        final Clans clans = mock(Clans.class);
        when(clans.getConfig("settlers")).thenReturn(yaml);
        when(clans.getReloadables()).thenReturn(new ArrayList<>());
        config = new SettlerConfig(clans);
    }

    @Test
    void ac19_theShippedLeaveLineIsBelowMinus40For48Hours() {
        assertEquals(-40, config.morale("leave-below", Double.NaN));
        assertEquals(48, config.morale("leave-after-hours", Double.NaN));
    }

    @Test
    void ac21_theShippedFoodCapIs30() {
        assertEquals(30, config.morale("food-max", Double.NaN));
    }

    @Test
    void ac23_theShippedIdleNumbersAreThePrds() {
        assertEquals(24, config.morale("idle-after-hours", Double.NaN));
        assertEquals(-1, config.morale("idle-per-hour", Double.NaN));
        assertEquals(-30, config.morale("idle-floor", Double.NaN));
    }

    @Test
    void ac24_theShippedDismissalNumbersAreThePrds() {
        assertEquals(-10, config.morale("dismissal", Double.NaN));
        assertEquals(48, config.morale("dismissal-hours", Double.NaN));
        assertEquals(-30, config.morale("dismissal-floor", Double.NaN));
    }
}
