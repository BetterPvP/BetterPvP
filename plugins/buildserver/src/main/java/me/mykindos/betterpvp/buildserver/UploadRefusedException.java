package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;

/** An upload that isn't taken, with the reason for the player. */
@Getter
class UploadRefusedException extends IOException {

    private final Component reason;

    /** The reason is one of the {@code buildserver.upload.refused} translations. */
    UploadRefusedException(String reason, ComponentLike... arguments) {
        super("Upload refused: " + reason);
        this.reason = Component.translatable("buildserver.upload.refused." + reason, arguments);
    }
}
