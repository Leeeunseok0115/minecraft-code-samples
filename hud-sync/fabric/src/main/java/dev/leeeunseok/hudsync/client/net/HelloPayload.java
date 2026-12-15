package dev.leeeunseok.hudsync.client.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 접속할 때 한 번, 모드가 있다는 것과 프로토콜 번호를 알린다. */
public record HelloPayload(int protocol) implements CustomPacketPayload {
    public static final Type<HelloPayload> TYPE = new Type<>(Protocol.id("hello"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HelloPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeVarInt(p.protocol()),
            buf -> new HelloPayload(buf.readVarInt()));

    @Override
    public Type<HelloPayload> type() {
        return TYPE;
    }
}
