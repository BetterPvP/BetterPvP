package me.mykindos.betterpvp.core.chat.channels;

import me.mykindos.betterpvp.chatcheck.ForgetfulChannel;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every chat channel in core but the server channel says who hears it, since the default throws in a live chat.
 */
class ChatChannelAudienceTest {

    @Test
    void everyCoreChannelButTheServerChannelHasAnAudience() {
        assertEquals(Set.of(), ChatChannelChecks.withoutAudience("me.mykindos.betterpvp.core"));
    }

    @Test
    void aChannelWithoutAnAudienceIsFound() {
        assertEquals(Set.of(ForgetfulChannel.class.getName()),
                ChatChannelChecks.withoutAudience("me.mykindos.betterpvp.chatcheck"));
    }
}
