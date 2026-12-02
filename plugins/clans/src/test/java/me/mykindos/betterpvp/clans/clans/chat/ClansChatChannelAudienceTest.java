package me.mykindos.betterpvp.clans.clans.chat;

import me.mykindos.betterpvp.core.chat.channels.ChatChannelChecks;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every chat channel in Clans says who hears it, since the default throws in a live chat.
 */
class ClansChatChannelAudienceTest {

    @Test
    void everyClansChannelHasAnAudience() {
        assertEquals(Set.of(), ChatChannelChecks.withoutAudience("me.mykindos.betterpvp.clans"));
    }
}
