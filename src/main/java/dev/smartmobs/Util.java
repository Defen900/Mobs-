package dev.smartmobs;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Util {
    private Util() {
    }

    public static double rnd(double min, double max) {
        return min + ThreadLocalRandom.current().nextDouble() * (max - min);
    }

    public static boolean valid(Player p) {
        GameMode g = p.getGameMode();
        return p.isValid() && !p.isDead() && (g == GameMode.SURVIVAL || g == GameMode.ADVENTURE);
    }

    /** Цель моба, а если её нет — ближайший подходящий игрок в радиусе. */
    public static Player findTarget(Mob m, double radius) {
        if (m.getTarget() instanceof Player tp && valid(tp)) return tp;
        Location l = m.getLocation();
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player pl : m.getWorld().getNearbyPlayers(l, radius, Util::valid)) {
            double d = pl.getLocation().distanceSquared(l);
            if (d < bd) {
                bd = d;
                best = pl;
            }
        }
        return best;
    }

    public static boolean owned(Location l) {
        return Bukkit.isOwnedByCurrentRegion(l);
    }

    public static boolean owned(Entity e) {
        return Bukkit.isOwnedByCurrentRegion(e);
    }

    /** Нормализованное направление (если точки совпадают — нулевой вектор). */
    public static Vector dir(Location from, Location to) {
        Vector v = to.toVector().subtract(from.toVector());
        if (v.lengthSquared() < 1.0E-6) return new Vector(0, 0, 0);
        return v.normalize();
    }

    public static Vector horizDir(Location from, Location to) {
        Vector v = to.toVector().subtract(from.toVector());
        v.setY(0);
        if (v.lengthSquared() < 1.0E-6) return new Vector(0, 0, 0);
        return v.normalize();
    }

    public static void moveTo(Mob m, Location l, double speed) {
        m.getPathfinder().moveTo(l, speed);
    }

    public static void moveAway(Mob m, Location from, double dist, double speed) {
        Vector v = horizDir(from, m.getLocation());
        if (v.lengthSquared() < 1.0E-6) {
            v = new Vector(rnd(-1, 1), 0, rnd(-1, 1));
            if (v.lengthSquared() < 1.0E-6) v = new Vector(1, 0, 0);
            v.normalize();
        }
        moveTo(m, m.getLocation().add(v.multiply(dist)), speed);
    }

    /** Существа рядом, которыми владеет текущий регион (безопасно для Folia). */
    public static List<Entity> nearbyOwned(Mob m, double x, double y, double z) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : m.getNearbyEntities(x, y, z)) {
            if (owned(e)) out.add(e);
        }
        return out;
    }

    // ---------------- Атрибуты и эффекты ----------------

    public static void attr(Mob m, Attribute a, double mult) {
        AttributeInstance ai = m.getAttribute(a);
        if (ai != null) ai.setBaseValue(ai.getBaseValue() * mult);
    }

    public static void attrSet(Mob m, Attribute a, double value) {
        AttributeInstance ai = m.getAttribute(a);
        if (ai != null) ai.setBaseValue(value);
    }

    public static double maxHealth(LivingEntity e) {
        AttributeInstance ai = e.getAttribute(Attribute.MAX_HEALTH);
        return ai != null ? ai.getValue() : 20.0;
    }

    public static void effect(LivingEntity e, PotionEffectType type, int ticks, int amplifier) {
        e.addPotionEffect(new PotionEffect(type, ticks, amplifier, false, true));
    }

    public static void permEffect(LivingEntity e, PotionEffectType type, int amplifier) {
        e.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, false, false));
    }

    // ---------------- Предметы ----------------

    public static Material material(String name, Material def) {
        Material m = name == null ? null : Material.matchMaterial(name);
        return m != null ? m : def;
    }

    public static ItemStack item(Material m, Enchantment e1, int l1) {
        ItemStack it = new ItemStack(m);
        if (e1 != null) it.addUnsafeEnchantment(e1, l1);
        return it;
    }

    public static void armor(Mob m, String prefix, int protection, float dropChance) {
        EntityEquipment eq = m.getEquipment();
        ItemStack[] pieces = new ItemStack[4];
        String[] parts = {"_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"};
        for (int i = 0; i < 4; i++) {
            Material mat = Material.matchMaterial(prefix + parts[i]);
            if (mat == null) return;
            pieces[i] = item(mat, protection > 0 ? Enchantment.PROTECTION : null, protection);
        }
        eq.setHelmet(pieces[0]);
        eq.setChestplate(pieces[1]);
        eq.setLeggings(pieces[2]);
        eq.setBoots(pieces[3]);
        eq.setHelmetDropChance(dropChance);
        eq.setChestplateDropChance(dropChance);
        eq.setLeggingsDropChance(dropChance);
        eq.setBootsDropChance(dropChance);
    }

    // ---------------- Блоки ----------------

    public static Location safe(Location l) {
        if (!owned(l)) return l;
        World w = l.getWorld();
        for (int dy = 0; dy <= 3; dy++) {
            Block b = w.getBlockAt(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ());
            if (b.isPassable() && b.getRelative(BlockFace.UP).isPassable()) {
                return b.getLocation().add(0.5, 0, 0.5);
            }
        }
        return l;
    }

    /** Ставит временный блок, который исчезает через заданное время. */
    public static void placeTemp(SmartMobsPlugin p, Block b, Material mat, double seconds) {
        if (!b.getType().isAir() || !owned(b.getLocation())) return;
        b.setType(mat);
        long ticks = Math.max(1L, (long) (seconds * 20));
        Bukkit.getRegionScheduler().runDelayed(p, b.getLocation(), task -> {
            if (b.getType() == mat) b.setType(Material.AIR);
        }, ticks);
    }

    public static void placeTemp(SmartMobsPlugin p, Block b, Material mat) {
        placeTemp(p, b, mat, p.getConfig().getDouble("settings.temp-block-seconds", 30));
    }

    /** Ломает один блок на пути к игроку (ступня или голова). */
    public static void mineToward(Mob m, Player target, double maxHardness, boolean drops) {
        Location ml = m.getLocation();
        Vector d = target.getLocation().toVector().subtract(ml.toVector());
        int bx = 0;
        int bz = 0;
        if (Math.abs(d.getX()) >= Math.abs(d.getZ())) bx = d.getX() > 0 ? 1 : -1;
        else bz = d.getZ() > 0 ? 1 : -1;
        Block feet = m.getWorld().getBlockAt(ml.getBlockX() + bx, ml.getBlockY(), ml.getBlockZ() + bz);
        Block[] candidates = {feet, feet.getRelative(BlockFace.UP)};
        for (Block b : candidates) {
            Material mt = b.getType();
            if (!mt.isSolid()) continue;
            float h = mt.getHardness();
            if (h < 0 || h > maxHardness) continue;
            if (!owned(b.getLocation())) continue;
            if (b.getState() instanceof TileState) continue;
            Location c = b.getLocation().add(0.5, 0.5, 0.5);
            if (drops) {
                b.breakNaturally();
            } else {
                b.getWorld().spawnParticle(Particle.BLOCK, c, 20, 0.3, 0.3, 0.3, b.getBlockData());
                b.getWorld().playSound(c, b.getBlockData().getSoundGroup().getBreakSound(), 1f, 1f);
                b.setType(Material.AIR);
            }
            return;
        }
    }

    // ---------------- Стрельба ----------------

    public static Arrow shootArrow(Mob m, LivingEntity t, double speed, double spread, boolean crit, boolean predict) {
        Location from = m.getEyeLocation();
        Location to = t.getEyeLocation();
        Vector v = to.toVector().subtract(from.toVector());
        if (predict) {
            double time = v.length() / speed;
            v.add(t.getVelocity().multiply(time));
        }
        if (v.lengthSquared() < 1.0E-6) return null;
        v.normalize().multiply(speed);
        if (spread > 0) {
            v.add(new Vector(rnd(-spread, spread), rnd(-spread, spread), rnd(-spread, spread)));
        }
        Arrow a = m.launchProjectile(Arrow.class, v);
        a.setCritical(crit);
        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        return a;
    }
}
