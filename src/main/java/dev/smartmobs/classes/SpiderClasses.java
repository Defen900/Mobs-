package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

public final class SpiderClasses {
    private SpiderClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new Hunter(), new Weaver(), new Venomous());
    }

    private static final EntityType[] SP = {EntityType.SPIDER, EntityType.CAVE_SPIDER};

    /** Прыгает на игрока и замедляет. */
    static final class Hunter extends MobClass {
        Hunter() {
            super("spider_hunter", "Паук-охотник", SP);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < 3 || d > p.d(id, "leap-distance", 9)) return;
            if (!ready(m, "leap", now, cd(p, 5))) return;
            Vector v = Util.dir(m.getLocation(), t.getLocation().add(0, 0.5, 0)).multiply(1.15);
            v.setY(Math.max(0.5, v.getY() + 0.3));
            m.setVelocity(v);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            Util.effect(v, PotionEffectType.SLOWNESS, 80, 1);
        }
    }

    /** Опутывает игрока паутиной (временной). */
    static final class Weaver extends MobClass {
        Weaver() {
            super("spider_weaver", "Паук-ткач", SP);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < 3 || d > 14 || !m.hasLineOfSight(t)) return;
            if (!ready(m, "web", now, cd(p, 12))) return;
            double life = p.d(id, "web-seconds", 6);
            Location c = t.getLocation();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block b = c.clone().add(dx, 0, dz).getBlock();
                    if (b.getType().isAir()) Util.placeTemp(p, b, Material.COBWEB, life);
                }
            }
        }
    }

    /** Яд сильнее, чем у обычных пауков. */
    static final class Venomous extends MobClass {
        Venomous() {
            super("spider_venomous", "Ядовитый паук", SP);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            int amp = m.getLocation().getBlock().getLightLevel() < 7 ? 2 : 1;
            Util.effect(v, PotionEffectType.POISON, (int) (p.d(id, "poison-seconds", 6) * 20), amp - 1);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            // Чуть быстрее обычного, чтобы яд успевал подействовать.
            Util.permEffect(m, PotionEffectType.SPEED, 0);
        }
    }
}
