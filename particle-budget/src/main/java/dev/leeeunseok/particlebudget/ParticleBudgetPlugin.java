package dev.leeeunseok.particlebudget;

import com.comphenix.protocol.ProtocolLibrary;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ParticleBudgetPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, Viewer> viewers = new ConcurrentHashMap<>();
    private volatile BudgetRules rules;
    private long statsSince = System.currentTimeMillis();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        rules = BudgetRules.load(getConfig());
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::trackPositions, 1, 1);
        ProtocolLibrary.getProtocolManager().addPacketListener(new ParticleFilter(this));
    }

    @Override
    public void onDisable() {
        ProtocolLibrary.getProtocolManager().removePacketListeners(this);
        viewers.clear();
    }

    BudgetRules rules() {
        return rules;
    }

    Viewer viewer(Player p) {
        return viewers.computeIfAbsent(p.getUniqueId(), id -> new Viewer());
    }

    private void trackPositions() {
        for (Player p : getServer().getOnlinePlayers()) {
            Location l = p.getLocation();
            viewer(p).moveTo(l.getX(), l.getY() + 1, l.getZ());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        viewers.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equals("particles")) return setLevel(sender, args);
        if (args.length == 0 || args[0].equals("stats")) {
            sendStats(sender);
            return true;
        }
        if (!args[0].equals("reload")) return false;
        reloadConfig();
        rules = BudgetRules.load(getConfig());
        sender.sendMessage("설정을 다시 읽었습니다");
        return true;
    }

    private boolean setLevel(CommandSender sender, String[] args) {
        Level level = args.length == 1 ? Level.parse(args[0]) : null;
        if (level == null || !(sender instanceof Player)) return false;
        viewer((Player) sender).level = level;
        sender.sendMessage("파티클: " + level.key());
        return true;
    }

    private void sendStats(CommandSender sender) {
        long now = System.currentTimeMillis();
        double seconds = Math.max(1, (now - statsSince) / 1000.0);
        statsSince = now;
        long passed = 0, dropped = 0;
        for (Viewer v : viewers.values()) {
            long[] d = v.drain();
            passed += d[0];
            dropped += d[1];
        }
        long total = Math.max(1, passed + dropped);
        sender.sendMessage(String.format("%s · 최근 %.0f초 · 보냄 %,d (초당 %,.0f) · 버림 %,d (%.0f%%)",
                rules.enabled() ? "켜짐" : "꺼짐", seconds, passed, passed / seconds, dropped, dropped * 100.0 / total));
    }
}
