package me.mykindos.betterpvp.game.framework.model.chat;

import me.mykindos.betterpvp.core.chat.channels.ChatChannelChecks;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every chat channel in Game says who hears it, since the default throws in a live chat.
 */
class GameChatChannelAudienceTest {

    @Test
    void everyGameChannelHasAnAudience() {
        assertEquals(Set.of(), ChatChannelChecks.withoutAudience("me.mykindos.betterpvp.game"));
    }
}
