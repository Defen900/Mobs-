package dev.smartmobs;

import dev.smartmobs.classes.CreeperClasses;
import dev.smartmobs.classes.IllagerClasses;
import dev.smartmobs.classes.MiscClasses;
import dev.smartmobs.classes.SkeletonClasses;
import dev.smartmobs.classes.SpiderClasses;
import dev.smartmobs.classes.ZombieClasses;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class MobManager {
    private final SmartMobsPlugin plugin;
    private final Map<String, MobClass> byId = new LinkedHashMap<>();
    private final Set<UUID> running = ConcurrentHashMap.newKeySet();
    private final Set<UUID> warned = ConcurrentHashMap.newKeySet();

    public MobManager(SmartMobsPlugin plugin) {
        this.plugin = plugin;
        List<MobClass> all = new ArrayList<>();
        all.addAll(ZombieClasses.all());
        all.addAll(SkeletonClasses.all());
        all.addAll(CreeperClasses.all());
        all.addAll(SpiderClasses.all());
        all.addAll(IllagerClasses.all());
        all.addAll(MiscClasses.all());
        for (MobClass c : all) byId.put(c.id, c);
    }

    public Collection<MobClass> classes() {
        return byId.values();
    }

    public MobClass byId(String id) {
        return byId.get(id);
    }

    public MobClass classOf(Mob m) {
        String id = m.getPersistentDataContainer().get(plugin.keys().cls, PersistentDataType.STRING);
        return id == null ? null : byId.get(id);
    }

    // ---------------- Назначение при спавне ----------------

    public void onSpawn(Mob mob, SpawnReason reason) {
        if (!mob.isValid()) return;
        PersistentDataContainer pdc = mob.getPersistentDataContainer();
        if (pdc.has(plugin.keys().minion, PersistentDataType.BYTE)) return;
        if (pdc.has(plugin.keys().cls, PersistentDataType.STRING)) {
            resume(mob);
            return;
        }
        if (!plugin.getConfig().getStringList("settings.spawn-reasons").contains(reason.name())) return;

        Tier tier = rollTier(mob.getLocation());
        MobClass cls = null;
        boolean always = tier == Tier.ELITE && plugin.getConfig().getBoolean("settings.elite-always-class", true);
        if (always || ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("settings.class-chance", 0.2)) {
            cls = pick(mob.getType());
        }
        if (tier == Tier.NORMAL && cls == null) return;
        assign(mob, cls, tier);
    }

    /** Применяет тир и класс (используется и при спавне, и командой /smartmobs spawn). */
    public void assign(Mob mob, MobClass cls, Tier tier) {
        PersistentDataContainer pdc = mob.getPersistentDataContainer();
        if (cls != null) pdc.set(plugin.keys().cls, PersistentDataType.STRING, cls.id);
        pdc.set(plugin.keys().tier, PersistentDataType.STRING, tier.name());

        applyTier(mob, tier);
        if (tier != Tier.NORMAL) applyGear(mob, tier);
        if (cls != null) cls.apply(mob, tier, plugin);
        applyName(mob, cls, tier);
        if (cls != null) startAi(mob, cls);
    }

    /** Возобновляет ИИ у моба после загрузки чанка. */
    public void resume(Mob mob) {
        MobClass cls = classOf(mob);
        if (cls != null) startAi(mob, cls);
    }

    private MobClass pick(EntityType type) {
        List<MobClass> list = new ArrayList<>();
        double total = 0;
        for (MobClass c : byId.values()) {
            if (!c.allows(type) || !plugin.b(c.id, "enabled", true)) continue;
            double w = plugin.d(c.id, "weight", 1.0);
            if (w <= 0) continue;
            list.add(c);
            total += w;
        }
        if (list.isEmpty()) return null;
        double r = ThreadLocalRandom.current().nextDouble() * total;
        for (MobClass c : list) {
            r -= plugin.d(c.id, "weight", 1.0);
            if (r <= 0) return c;
        }
        return list.get(list.size() - 1);
    }

    // ---------------- Тиры ----------------

    private Tier rollTier(Location loc) {
        double factor = 1.0;
        if (plugin.getConfig().getBoolean("distance-scaling.enabled", true)) {
            double radius = plugin.getConfig().getDouble("distance-scaling.world-radius", 10000);
            double max = plugin.getConfig().getDouble("distance-scaling.max-multiplier", 4.0);
            Location sp = loc.getWorld().getSpawnLocation();
            double dist = Math.hypot(loc.getX() - sp.getX(), loc.getZ() - sp.getZ());
            factor = Math.min(max, 1.0 + (dist / Math.max(1.0, radius)) * (max - 1.0));
        }
        double elite = plugin.getConfig().getDouble("tiers.elite.chance", 0.01) * factor;
        double hardened = plugin.getConfig().getDouble("tiers.hardened.chance", 0.05) * factor;
        double r = ThreadLocalRandom.current().nextDouble();
        if (r < elite) return Tier.ELITE;
        if (r < elite + hardened) return Tier.HARDENED;
        return Tier.NORMAL;
    }

    private void applyTier(Mob m, Tier t) {
        if (t == Tier.NORMAL) return;
        String k = "tiers." + t.key() + ".";
        boolean elite = t == Tier.ELITE;
        double hp = plugin.getConfig().getDouble(k + "health-mult", elite ? 2.0 : 1.3);
        double dmg = plugin.getConfig().getDouble(k + "damage-mult", elite ? 1.5 : 1.2);
        double spd = plugin.getConfig().getDouble(k + "speed-mult", elite ? 1.1 : 1.05);
        AttributeInstance a = m.getAttribute(Attribute.MAX_HEALTH);
        if (a != null) {
            a.setBaseValue(a.getBaseValue() * hp);
            m.setHealth(Math.min(a.getValue(), a.getValue()));
        }
        Util.attr(m, Attribute.ATTACK_DAMAGE, dmg);
        Util.attr(m, Attribute.MOVEMENT_SPEED, spd);
    }

    private void applyName(Mob m, MobClass cls, Tier tier) {
        if (cls == null && tier == Tier.NORMAL) return;
        String base = cls != null ? cls.name : prettyType(m.getType());
        String prefix = switch (tier) {
            case ELITE -> "Элитный ";
            case HARDENED -> "Закалённый ";
            default -> "";
        };
        NamedTextColor color = switch (tier) {
            case ELITE -> NamedTextColor.GOLD;
            case HARDENED -> NamedTextColor.YELLOW;
            default -> NamedTextColor.WHITE;
        };
        m.customName(Component.text(prefix + base, color));
        m.setCustomNameVisible(false); // имя видно, только когда смотришь на моба
    }

    private static String prettyType(EntityType t) {
        String s = t.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---------------- Экипировка ----------------

    private void applyGear(Mob m, Tier tier) {
        EntityType t = m.getType();
        boolean elite = tier == Tier.ELITE;
        String prefix = plugin.getConfig().getString(elite ? "gear.elite-armor" : "gear.hardened-armor", elite ? "DIAMOND" : "IRON");
        int prot = elite ? plugin.getConfig().getInt("gear.elite-protection", 2) : 0;
        float drop = (float) plugin.getConfig().getDouble("gear.drop-chance", 0.1);
        EntityEquipment eq = m.getEquipment();
        if (eq == null) return;

        switch (t) {
            case ZOMBIE, HUSK, DROWNED -> {
                Util.armor(m, prefix, prot, drop);
                eq.setItemInMainHand(Util.item(elite ? Material.DIAMOND_SWORD : Material.IRON_SWORD,
                        elite ? Enchantment.SHARPNESS : null, 2));
                eq.setItemInMainHandDropChance(drop);
            }
            case SKELETON, STRAY -> {
                Util.armor(m, prefix, prot, drop);
                ItemStack bow = Util.item(Material.BOW, Enchantment.POWER, elite ? 3 : 1);
                if (elite) bow.addUnsafeEnchantment(Enchantment.PUNCH, 1);
                eq.setItemInMainHand(bow);
                eq.setItemInMainHandDropChance(drop);
            }
            case WITHER_SKELETON, PIGLIN_BRUTE -> {
                Util.armor(m, elite ? "NETHERITE" : "GOLDEN", prot, drop);
            }
            case VINDICATOR -> {
                Util.armor(m, prefix, prot, drop);
                eq.setItemInMainHand(Util.item(elite ? Material.NETHERITE_AXE : Material.IRON_AXE,
                        elite ? Enchantment.SHARPNESS : null, 3));
                eq.setItemInMainHandDropChance(drop);
            }
            case PILLAGER -> {
                ItemStack cb = Util.item(Material.CROSSBOW, Enchantment.QUICK_CHARGE, elite ? 3 : 1);
                eq.setItemInMainHand(cb);
                eq.setItemInMainHandDropChance(drop);
            }
            default -> {
            }
        }
    }

    // ---------------- Цикл ИИ ----------------

    private void startAi(Mob mob, MobClass cls) {
        UUID id = mob.getUniqueId();
        if (!running.add(id)) return;
        long interval = Math.max(2, plugin.getConfig().getInt("settings.ai-interval-ticks", 10));
        double radius = plugin.getConfig().getDouble("settings.active-radius", 32);

        mob.getScheduler().runAtFixedRate(plugin, task -> {
            if (!mob.isValid() || mob.isDead()) {
                task.cancel();
                stop(id);
                return;
            }
            Player target = Util.findTarget(mob, radius);
            if (target == null && !cls.idleTick()) return;
            try {
                cls.tick(mob, target, plugin, System.currentTimeMillis());
            } catch (Throwable ex) {
                if (warned.add(id)) {
                    plugin.getLogger().warning("Ошибка в классе " + cls.id + ": " + ex);
                }
            }
        }, () -> stop(id), 1L + ThreadLocalRandom.current().nextInt((int) interval), interval);
    }

    private void stop(UUID id) {
        running.remove(id);
        warned.remove(id);
        Cooldowns.clear(id);
    }
}
