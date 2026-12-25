package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** The player pressed a button. Whoever receives this checks again whether they may. */
@Value
public class Press {

    /** Goes to the build server. Answered by the proxies. */
    public static final String BUILD_SERVER = "build-server";
    /** Leaves the build server. Answered by the proxies. */
    public static final String LEAVE = "leave";
    /** Has the uploaded world the player is in become a build. Answered by the build server. */
    public static final String EDIT_HERE = "edit-here";
    /** Opens the list of builds. Answered by the build server. */
    public static final String BUILDS = "builds";
    /** Opens the list of structures of the build the player is in. Answered by the build server. */
    public static final String STRUCTURES = "structures";
    /** Opens the list of uploads. Answered by the build server. */
    public static final String UPLOADS = "uploads";

    /** Asks what the build the player is in can go live as. Answered by the build server. */
    public static final String PUBLISH = "publish";

    String action;
}
