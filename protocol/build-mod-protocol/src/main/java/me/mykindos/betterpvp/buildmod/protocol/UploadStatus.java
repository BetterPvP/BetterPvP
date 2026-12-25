package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** How far the server is with a file of the mod. */
@Value
public class UploadStatus {

    /** The server has {@code received} bytes and waits for more. */
    public static final String SENDING = "sending";
    /** The server has it all and looks through it. */
    public static final String CHECKING = "checking";
    public static final String DONE = "done";
    /** Stops here, for the reason in {@code problem}. */
    public static final String REFUSED = "refused";

    int id;
    String state;
    long received;
    /** In the player's language. Null unless it is refused. */
    String problem;
}
