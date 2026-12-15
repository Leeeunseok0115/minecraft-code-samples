package dev.leeeunseok.hudsync.client.net;

import net.minecraft.resources.Identifier;

public final class Protocol {
    /** 서버의 Packets.PROTOCOL 과 같아야 한다. */
    public static final int VERSION = 1;

    private Protocol() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("hudsync", path);
    }
}
