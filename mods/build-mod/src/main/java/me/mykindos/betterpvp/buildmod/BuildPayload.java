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

    private final byte[] bytes;

    static BuildPayload of(Object message) {
        return new BuildPayload(BuildModCodec.encode(message));
    }

    Optional<Object> read() {
        return BuildModCodec.decode(bytes);
    }

    @Override
    public Type<BuildPayload> type() {
        return TYPE;
    }
}
