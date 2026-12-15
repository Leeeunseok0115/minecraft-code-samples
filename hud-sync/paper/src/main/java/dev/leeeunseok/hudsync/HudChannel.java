package dev.leeeunseok.hudsync;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.Messenger;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 모드가 hello 를 보낸 플레이어에게만, 값이 바뀌었을 때만 보낸다. 메인 스레드 전용. */
final class HudChannel {
    private static final byte[] NOTHING_SENT = {};

    private final Plugin plugin;
    private final Map<UUID, byte[]> lastSent = new HashMap<>();

    HudChannel(Plugin plugin) {
        this.plugin = plugin;
    }

    void register() {
        Messenger messenger = plugin.getServer().getMessenger();
        messenger.registerOutgoingPluginChannel(plugin, Packets.STATE);
        messenger.registerIncomingPluginChannel(plugin, Packets.HELLO, (channel, player, bytes) -> onHello(player, bytes));
    }

    void unregister() {
        Messenger messenger = plugin.getServer().getMessenger();
        messenger.unregisterOutgoingPluginChannel(plugin);
        messenger.unregisterIncomingPluginChannel(plugin);
        lastSent.clear();
    }

    private void onHello(Player player, byte[] bytes) {
        int protocol = Packets.readHello(bytes);
        if (protocol == Packets.PROTOCOL) {
            lastSent.put(player.getUniqueId(), NOTHING_SENT);
            return;
        }
        lastSent.remove(player.getUniqueId());
        plugin.getLogger().warning(player.getName() + " 모드 프로토콜 " + protocol + " (서버 " + Packets.PROTOCOL + "), HUD 를 보내지 않음");
    }

    boolean hasMod(Player player) {
        return lastSent.containsKey(player.getUniqueId());
    }

    void send(Player player, Packets.State state) {
        byte[] last = lastSent.get(player.getUniqueId());
        // 클라이언트가 채널을 등록하기 전에 보낸 패킷은 Paper 가 말없이 버린다
        if (last == null || !player.getListeningPluginChannels().contains(Packets.STATE)) return;
        byte[] bytes = Packets.state(state);
        if (Arrays.equals(last, bytes)) return;
        player.sendPluginMessage(plugin, Packets.STATE, bytes);
        lastSent.put(player.getUniqueId(), bytes);
    }

    /** 채널이 다시 등록되면 값이 그대로여도 한 번 더 보낸다. */
    void resend(Player player) {
        lastSent.replace(player.getUniqueId(), NOTHING_SENT);
    }

    void forget(Player player) {
        lastSent.remove(player.getUniqueId());
    }
}
