package dev.smartmobs;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SmartMobsPlugin extends JavaPlugin {

    private Keys keys;
    private MobManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        keys = new Keys(this);
        manager = new MobManager(this);
        getServer().getPluginManager().registerEvents(new MobListener(this), this);

        PluginCommand cmd = getCommand("smartmobs");
        if (cmd != null) {
            SmartMobsCommand handler = new SmartMobsCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
        getLogger().info("SmartMobs включён. Классов мобов: " + manager.classes().size());
    }

    public Keys keys() {
        return keys;
    }

    public MobManager manager() {
        return manager;
    }

    // ---- Помощники чтения настроек класса: classes.<id>.<key> ----

    public double d(String cls, String key, double def) {
        return getConfig().getDouble("classes." + cls + "." + key, def);
    }

    public int i(String cls, String key, int def) {
        return getConfig().getInt("classes." + cls + "." + key, def);
    }

    public boolean b(String cls, String key, boolean def) {
        return getConfig().getBoolean("classes." + cls + "." + key, def);
    }

    public String s(String cls, String key, String def) {
        return getConfig().getString("classes." + cls + "." + key, def);
    }
}
