package dev.leeeunseok.hudsync;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** 패킷 형식. 바꾸면 PROTOCOL 과 클라이언트의 Protocol.VERSION 을 같이 올린다. */
final class Packets {
    static final int PROTOCOL = 1;
    static final String HELLO = "hudsync:hello", STATE = "hudsync:state";

    record State(int hp, int maxHp, int level, int expPercent) {}

    private Packets() {}

    static byte[] state(State s) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(16);
        try {
            DataOutputStream out = new DataOutputStream(bytes);
            writeVarInt(out, PROTOCOL);
            writeVarInt(out, s.hp());
            writeVarInt(out, s.maxHp());
            writeVarInt(out, s.level());
            writeVarInt(out, s.expPercent());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** @return 클라이언트 프로토콜 번호, 깨진 패킷이면 -1 */
    static int readHello(byte[] bytes) {
        try {
            return readVarInt(new DataInputStream(new ByteArrayInputStream(bytes)));
        } catch (IOException e) {
            return -1;
        }
    }

    static void writeVarInt(DataOutputStream out, int v) throws IOException {
        while ((v & ~0x7F) != 0) {
            out.writeByte((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    static int readVarInt(DataInputStream in) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            byte b = in.readByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
        }
        throw new IOException("VarInt 가 너무 길다");
    }
}
