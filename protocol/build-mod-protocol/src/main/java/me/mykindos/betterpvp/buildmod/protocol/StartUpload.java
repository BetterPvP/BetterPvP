package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Offers a file. Its bytes follow as {@link UploadPart}s once an {@link UploadStatus} accepts it. A new one replaces the last. */
@Value
public class StartUpload {

    /** Picked by the mod, and different each time. */
    int id;
    /** The file's name, to show to people. What the file is, the server finds out from its bytes. */
    String name;
    long size;
}
