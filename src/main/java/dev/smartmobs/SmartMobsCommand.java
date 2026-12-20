package dev.smartmobs;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.ArrayList;
import java.util.List;

public final class SmartMobsCommand implements CommandExecutor, TabCompleter {
    private final SmartMobsPlugin plugin;

    public SmartMobsCommand(SmartMobsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("smartmobs.admin")) {
            sender.sendMessage("У вас нет прав.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("Использование: /smartmobs <reload | list | spawn <класс> [normal|hardened|elite]>");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage("SmartMobs: конфиг перезагружен.");
            }
            case "list" -> {
                StringBuilder sb = new StringBuilder("Классы мобов:");
                for (MobClass c : plugin.manager().classes()) {
                    sb.append("\n - ").append(c.id).append(" (").append(c.name).append(")")
                            .append(plugin.b(c.id, "enabled", true) ? "" : " [выкл]");
                }
                sender.sendMessage(sb.toString());
            }
            case "spawn" -> spawn(sender, args);
            default -> sender.sendMessage("Неизвестная подкоманда.");
        }
        return true;
    }

    private void spawn(CommandSender sender, String[] args) {
        if (!(sender instanceof Player pl)) {
            sender.sendMessage("Спавнить мобов может только игрок.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("Использование: /smartmobs spawn <класс> [normal|hardened|elite]");
            return;
        }
        MobClass cls = plugin.manager().byId(args[1].toLowerCase());
        if (cls == null) {
            sender.sendMessage("Неизвестный класс: " + args[1] + " (см. /smartmobs list)");
            return;
        }
        Tier tier = Tier.parse(args.length > 2 ? args[2] : null, Tier.NORMAL);
        EntityType type = cls.primary();
        Entity ent = pl.getWorld().spawnEntity(pl.getLocation(), type, CreatureSpawnEvent.SpawnReason.COMMAND);
        if (ent instanceof Mob mob) {
            plugin.manager().assign(mob, cls, tier);
            sender.sendMessage("Заспавнен: " + cls.name + " (" + tier.key() + ")");
        } else {
            ent.remove();
            sender.sendMessage("Не удалось создать моба.");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("reload", "list", "spawn")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            for (MobClass c : plugin.manager().classes()) {
                if (c.id.startsWith(args[1].toLowerCase())) out.add(c.id);
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("spawn")) {
            for (Tier t : Tier.values()) {
                if (t.key().startsWith(args[2].toLowerCase())) out.add(t.key());
            }
        }
        return out;
    }
}
