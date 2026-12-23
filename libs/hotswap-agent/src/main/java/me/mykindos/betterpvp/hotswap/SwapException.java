package me.mykindos.betterpvp.hotswap;

/** A change the running JVM can't take, which needs a restart instead. */
public final class SwapException extends Exception {

    public SwapException(String message) {
        super(message);
    }
}
