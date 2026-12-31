package dev.leeeunseok.actionbarhud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public final class ActionbarHudPlugin extends JavaPlugin implements Listener {
    private static final Key FONT = Key.key("actionbarhud", "hud");
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("actionbarhud".getBytes(StandardCharsets.UTF_8));
    private static final int UPDATE_TICKS = 2;
    // 액션바는 60틱 동안 보이고 마지막 20틱은 흐려진다
    private static final int RESEND_TICKS = 30;

    private record Sent(String text, int tick) {}

    private final Map<UUID, Sent> sent = new HashMap<>();
    private final Set<UUID> packLoaded = new HashSet<>();
    private HudFont font;
    private String packUrl;
    private byte[] packHash;
    private int tick;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        font = new HudFont();
        Path packFile = getDataFolder().toPath().resolve("pack.zip");
        try {
            byte[] pack = PackZip.write(font.files());
            packHash = PackZip.sha1(pack);
            Files.write(packFile, pack);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "리소스팩을 만들지 못했습니다", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        packUrl = getConfig().getString("pack-url", "");
        if (packUrl.isBlank()) {
            getLogger().warning(packFile + " 을 올린 주소를 config.yml 의 pack-url 에 적어야 HUD 가 나옵니다");
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getOnlinePlayers().forEach(this::sendPack);
        getServer().getScheduler().runTaskTimer(this, () -> updateAll(), UPDATE_TICKS, UPDATE_TICKS);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        sendPack(e.getPlayer());
    }

    // 팩이 없는 사람에게 보내면 네모 글자가 줄지어 보인다
    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent e) {
        if (!e.getID().equals(PACK_ID)) return;
        if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            packLoaded.add(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        packLoaded.remove(e.getPlayer().getUniqueId());
        sent.remove(e.getPlayer().getUniqueId());
    }

    private void sendPack(Player p) {
        p.setResourcePack(PACK_ID, packUrl, packHash, (Component) null, false);
    }

    private void updateAll() {
        tick += UPDATE_TICKS;
        for (Player p : getServer().getOnlinePlayers()) {
            if (packLoaded.contains(p.getUniqueId())) update(p);
        }
    }

    private void update(Player p) {
        if (p.isDead() || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) {
            if (sent.remove(p.getUniqueId()) != null) p.sendActionBar(Component.empty());
            return;
        }
        AttributeInstance maxHealth = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        double max = maxHealth == null ? 20 : maxHealth.getValue();
        String text = HudLine.render(font, p.getHealth(), max, p.getFoodLevel());

        Sent last = sent.get(p.getUniqueId());
        if (last != null && last.text().equals(text) && tick - last.tick() < RESEND_TICKS) return;
        p.sendActionBar(Component.text(text).font(FONT));
        sent.put(p.getUniqueId(), new Sent(text, tick));
    }
}
