package me.mykindos.betterpvp.placement;

import java.util.OptionalLong;
import java.util.UUID;

/** Which clan a player is in, so a joining player can be sent to their camp. */
public interface Memberships {

    /**
     * The player's clan, or empty for a player in none.
     *
     * @throws MembershipUnknownException when it cannot be found out, so a clan member is never taken for clanless
     */
    OptionalLong clanOf(UUID player) throws MembershipUnknownException;
}
