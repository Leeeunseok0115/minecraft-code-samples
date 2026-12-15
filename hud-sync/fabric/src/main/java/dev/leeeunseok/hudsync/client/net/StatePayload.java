package dev.leeeunseok.hudsync.client.net;

import dev.leeeunseok.hudsync.client.hud.HudState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** @param state 서버와 프로토콜이 다르면 null */
public record StatePayload(HudState state) implements CustomPacketPayload {
    public static final Type<StatePayload> TYPE = new Type<>(Protocol.id("state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC =
            StreamCodec.of(StatePayload::write, StatePayload::read);

    private static void write(RegistryFriendlyByteBuf buf, StatePayload p) {
        throw new UnsupportedOperationException("서버만 보내는 패킷");
    }

    private static StatePayload read(RegistryFriendlyByteBuf buf) {
        if (buf.readVarInt() != Protocol.VERSION) {
            buf.skipBytes(buf.readableBytes()); // 남기면 디코더가 접속을 끊는다
            return new StatePayload(null);
        }
        return new StatePayload(new HudState(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
    }

    @Override
    public Type<StatePayload> type() {
        return TYPE;
    }
}
