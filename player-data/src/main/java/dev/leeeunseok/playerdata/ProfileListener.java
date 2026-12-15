package dev.leeeunseok.playerdata;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;

final class ProfileListener implements Listener {
    private static final Component LOAD_FAILED = Component.text("데이터를 불러오지 못했습니다. 잠시 후 다시 접속해 주세요.");

    private final Plugin plugin;
    private final ProfileManager profiles;

    ProfileListener(Plugin plugin, ProfileManager profiles) {
        this.plugin = plugin;
        this.profiles = profiles;
    }

    /** 메인 스레드가 아니라서 여기서 DB 를 기다려도 서버가 멈추지 않는다. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        try {
            profiles.prepare(event.getUniqueId());
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, event.getName() + " 데이터 로드 실패", e);
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, LOAD_FAILED);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (profiles.activate(player.getUniqueId()) != null) return;
        plugin.getLogger().warning(player.getName() + " 의 데이터가 준비되지 않아 내보냅니다");
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.kick(LOAD_FAILED);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        profiles.unload(event.getPlayer().getUniqueId());
    }
}
