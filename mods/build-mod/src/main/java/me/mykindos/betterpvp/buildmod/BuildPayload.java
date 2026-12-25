package me.mykindos.betterpvp.buildmod;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** One message of the build protocol, as the game sends it. */
@RequiredArgsConstructor
final class BuildPayload implements CustomPacketPayload {

    static final Type<BuildPayload> TYPE = new Type<>(Identifier.parse(BuildModCodec.CHANNEL));
    static final StreamCodec<FriendlyByteBuf, BuildPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> buffer.writeBytes(payload.bytes), buffer -> {
                final byte[] bytes = new byte[buffer.readableBytes()];
                buffer.readBytes(bytes);
                return new BuildPayload(bytes);
            });

    private static final int MOST_BYTES = 32_000;

    private final byte[] bytes;

    static BuildPayload of(Object message) {
        return new BuildPayload(BuildModCodec.encode(message));
    }

    /** Whether a server takes it. The game disconnects someone who sends more. */
    boolean fits() {
        return bytes.length <= MOST_BYTES;
    }

    Optional<Object> read() {
        return BuildModCodec.decode(bytes);
    }

    @Override
    public Type<BuildPayload> type() {
        return TYPE;
    }
}
