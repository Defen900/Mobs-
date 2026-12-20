package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public final class CreeperClasses {
    private CreeperClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new Sapper(), new Charged(), new Minelayer());
    }

    /** Заходит сбоку и взрывается быстрее. */
    static final class Sapper extends MobClass {
        Sapper() {
            super("creeper_sapper", "Крипер-сапёр", EntityType.CREEPER);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            if (m instanceof Creeper c) c.setMaxFuseTicks(Math.max(8, p.i(id, "fuse-ticks", 18)));
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            Location ml = m.getLocation();
            Location tl = t.getLocation();
            double d = ml.distance(tl);
            if (d > 4 && d < 20 && ready(m, "flank", now, 1500)) {
                Vector fwd = Util.horizDir(ml, tl);
                Vector side = new Vector(-fwd.getZ(), 0, fwd.getX()).multiply(Math.random() < 0.5 ? 1 : -1);
                Location goal = tl.clone().add(side.multiply(4)).subtract(fwd.multiply(1.5));
                Util.moveTo(m, goal, 1.2);
            }
        }
    }

    /** Сразу заряженный молнией крипер. */
    static final class Charged extends MobClass {
        Charged() {
            super("creeper_charged", "Заряженный охотник", EntityType.CREEPER);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            if (m instanceof Creeper c) c.setPowered(true);
            Util.permEffect(m, PotionEffectType.SPEED, 0);
        }
    }

    /** Оставляет мины-ловушки, которые срабатывают при наступании. */
    static final class Minelayer extends MobClass {
        // Активные мины, чтобы не создавать лишних задач на одну клетку (ключ — блок).
        private static final ConcurrentHashMap<Block, Boolean> MINES = new ConcurrentHashMap<>();

        Minelayer() {
            super("creeper_minelayer", "Крипер-минёр", EntityType.CREEPER);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || m.getLocation().distanceSquared(t.getLocation()) > 25 * 25) return;
            if (!ready(m, "mine", now, cd(p, 8))) return;
            Block b = m.getLocation().getBlock();
            if (!b.getType().isAir() || MINES.putIfAbsent(b, Boolean.TRUE) != null) return;
            if (!b.getRelative(0, -1, 0).getType().isSolid()) {
                MINES.remove(b);
                return;
            }
            b.setType(Material.STONE_PRESSURE_PLATE);
            long life = (long) (p.d(id, "mine-seconds", 40) * 20);
            arm(p, b, life);
        }

        private void arm(SmartMobsPlugin p, Block b, long ticksLeft) {
            final long[] elapsed = {0L};
            org.bukkit.Bukkit.getRegionScheduler().runAtFixedRate(p, b.getLocation(), task -> {
                elapsed[0] += 5L;
                if (b.getType() != Material.STONE_PRESSURE_PLATE) {
                    MINES.remove(b);
                    task.cancel();
                    return;
                }
                Location c = b.getLocation().add(0.5, 0.2, 0.5);
                for (Player pl : b.getWorld().getNearbyPlayers(c, 1.1, 1.5, 1.1, Util::valid)) {
                    b.setType(Material.AIR);
                    b.getWorld().createExplosion(c, (float) p.d(id, "power", 2.0), false, false);
                    MINES.remove(b);
                    task.cancel();
                    return;
                }
                if (elapsed[0] >= ticksLeft) {
                    b.setType(Material.AIR);
                    b.getWorld().spawnParticle(Particle.SMOKE, c, 6, 0.2, 0.1, 0.2, 0.01);
                    MINES.remove(b);
                    task.cancel();
                }
            }, 5L, 5L);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_STONE_PLACE, 0.6f, 1f);
        }
    }
}
