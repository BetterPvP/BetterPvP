package me.mykindos.betterpvp.placement;

/** The Clans service could not say which clan a player is in, which is not the same as their being in none. */
public class MembershipUnknownException extends Exception {

    public MembershipUnknownException(String message) {
        super(message);
    }

    public MembershipUnknownException(String message, Throwable cause) {
        super(message, cause);
    }
}
