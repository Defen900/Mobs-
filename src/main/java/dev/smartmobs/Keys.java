package dev.smartmobs;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

public final class Keys {
    public final NamespacedKey cls;
    public final NamespacedKey tier;
    public final NamespacedKey minion;
    public final NamespacedKey stolen;
    public final NamespacedKey stolenAt;
    public final NamespacedKey noBlocks;

    public Keys(Plugin plugin) {
        cls = new NamespacedKey(plugin, "class");
        tier = new NamespacedKey(plugin, "tier");
        minion = new NamespacedKey(plugin, "minion");
        stolen = new NamespacedKey(plugin, "stolen_item");
        stolenAt = new NamespacedKey(plugin, "stolen_at");
        noBlocks = new NamespacedKey(plugin, "no_blocks");
    }
}
