package dev.leeeunseok.hudsync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class PacketsTest {
    /** 읽는 순서는 클라이언트의 StatePayload.read 와 같아야 한다. */
    @Test
    void stateFieldOrder() throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(
                Packets.state(new Packets.State(180, 250, 12, 64))));
        for (int expected : new int[]{Packets.PROTOCOL, 180, 250, 12, 64}) {
            assertEquals(expected, Packets.readVarInt(in));
        }
        assertEquals(0, in.available());
    }

    @Test
    void varIntBoundaries() throws IOException {
        for (int v : new int[]{0, 127, 128, 16_383, 16_384, Integer.MAX_VALUE, -1}) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Packets.writeVarInt(new DataOutputStream(bytes), v);
            assertEquals(v, Packets.readHello(bytes.toByteArray()));
        }
    }

    @Test
    void brokenHelloIsRejected() {
        assertEquals(-1, Packets.readHello(new byte[0]));
        assertEquals(-1, Packets.readHello(new byte[]{-1, -1, -1, -1, -1, -1}));
    }
}
