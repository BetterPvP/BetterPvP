package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Deletes an upload for everyone. The new {@link Uploads} are the answer. */
@Value
public class DeleteUpload {

    String id;
}
