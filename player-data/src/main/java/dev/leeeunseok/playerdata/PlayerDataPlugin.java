package dev.leeeunseok.playerdata;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class PlayerDataPlugin extends JavaPlugin {
    private StorageQueue queue;
    private ProfileStorage storage;
    private ProfileManager profiles;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        queue = new StorageQueue();
        try {
            getDataFolder().mkdirs();
            storage = openStorage(getConfig());
            queue.submit(() -> {
                storage.init();
                return null;
            }).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            // DB 없이 켜 두면 빈 데이터가 진짜 데이터를 덮을 수 있다
            getLogger().log(Level.SEVERE, "DB 를 열지 못해 플러그인을 끕니다", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        int startingPoints = getConfig().getInt("starting-points");
        profiles = new ProfileManager(storage, queue, getLogger(), () -> startingPoints);
        getServer().getPluginManager().registerEvents(new ProfileListener(this, profiles), this);

        long period = Math.max(10, getConfig().getLong("autosave-seconds", 300)) * 20;
        getServer().getScheduler().runTaskTimer(this, () -> {
            profiles.saveDirtyAsync();
            profiles.purgeStalePending(60_000);
        }, period, period);
    }

    @Override
    public void onDisable() {
        if (profiles != null) profiles.saveAllAndWait();
        if (queue != null && !queue.shutdown(10)) getLogger().warning("저장 작업이 제때 끝나지 않았습니다");
        if (storage != null) storage.close();
    }

    public ProfileManager profiles() {
        return profiles;
    }

    private ProfileStorage openStorage(FileConfiguration c) {
        String prefix = c.getString("storage.table-prefix", "player_");
        if (!"mysql".equalsIgnoreCase(c.getString("storage.type"))) {
            return SqlProfileStorage.sqlite(getDataFolder().toPath().resolve("data.db"), prefix);
        }
        return SqlProfileStorage.mysql(
                c.getString("storage.mysql.host", "localhost"), c.getInt("storage.mysql.port", 3306),
                c.getString("storage.mysql.database", "minecraft"),
                c.getString("storage.mysql.user", ""), c.getString("storage.mysql.password", ""),
                c.getBoolean("storage.mysql.use-ssl", true), prefix);
    }
}
