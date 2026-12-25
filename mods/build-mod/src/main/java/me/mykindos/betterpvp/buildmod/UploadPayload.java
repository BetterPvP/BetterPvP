package me.mykindos.betterpvp.buildmod;

import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.UploadPart;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** One {@link UploadPart}, as the game sends it. */
@RequiredArgsConstructor
final class UploadPayload implements CustomPacketPayload {

    static final Type<UploadPayload> TYPE = new Type<>(Identifier.parse(UploadPart.CHANNEL));
    static final StreamCodec<FriendlyByteBuf, UploadPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> buffer.writeBytes(payload.message), buffer -> {
                final byte[] message = new byte[buffer.readableBytes()];
                buffer.readBytes(message);
                return new UploadPayload(message);
            });

    final byte[] message;

    @Override
    public Type<UploadPayload> type() {
        return TYPE;
    }
}
