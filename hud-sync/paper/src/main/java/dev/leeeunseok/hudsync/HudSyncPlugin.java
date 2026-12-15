package dev.leeeunseok.hudsync;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class HudSyncPlugin extends JavaPlugin implements Listener {
    private static final int UPDATE_TICKS = 5;

    private final HudChannel hud = new HudChannel(this);

    @Override
    public void onEnable() {
        hud.register();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                if (hud.hasMod(p)) hud.send(p, snapshot(p));
            }
        }, UPDATE_TICKS, UPDATE_TICKS);
    }

    @Override
    public void onDisable() {
        hud.unregister();
    }

    @EventHandler
    public void onChannel(PlayerRegisterChannelEvent e) {
        if (e.getChannel().equals(Packets.STATE)) hud.resend(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        hud.forget(e.getPlayer());
    }

    private static Packets.State snapshot(Player p) {
        AttributeInstance maxHealth = p.getAttribute(Attribute.MAX_HEALTH);
        double max = maxHealth == null ? 20 : maxHealth.getValue();
        return new Packets.State((int) Math.ceil(p.getHealth()), (int) Math.ceil(max),
                p.getLevel(), Math.round(p.getExp() * 100));
    }
}
