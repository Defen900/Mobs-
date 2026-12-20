package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

public final class ZombieClasses {
    private ZombieClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new Bomber(), new Berserker(), new Miner(), new Builder(),
                new Tank(), new Necromancer(), new Infector());
    }

    private static final EntityType[] Z = {EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED};

    /** Печка на голове, бежит быстрее и взрывается рядом с игроком. */
    static final class Bomber extends MobClass {
        Bomber() {
            super("zombie_bomber", "Зомби-подрывник", Z);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            EntityEquipment eq = m.getEquipment();
            eq.setHelmet(new ItemStack(Material.FURNACE));
            eq.setHelmetDropChance(0f);
            Util.permEffect(m, PotionEffectType.SPEED, p.i(id, "speed-amplifier", 1));
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double r = p.d(id, "trigger-distance", 2.5);
            if (m.getLocation().distanceSquared(t.getLocation()) > r * r) return;
            if (!ready(m, "fuse", now, 60000)) return;
            int fuse = Math.max(1, p.i(id, "fuse-ticks", 20));
            m.getWorld().playSound(m.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 1f, 1f);
            m.getScheduler().runDelayed(p, task -> {
                Location l = m.getLocation();
                m.getWorld().createExplosion(l, (float) p.d(id, "power", 2.5), false,
                        p.b(id, "break-blocks", false), m);
                m.remove();
            }, null, fuse);
        }
    }

    /** Чем меньше здоровья — тем быстрее и сильнее бьёт. */
    static final class Berserker extends MobClass {
        Berserker() {
            super("zombie_berserker", "Зомби-берсерк", Z);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            double ratio = m.getHealth() / Util.maxHealth(m);
            int amp = ratio < 0.25 ? 2 : ratio < 0.5 ? 1 : -1;
            if (amp < 0) return;
            Util.effect(m, PotionEffectType.SPEED, 60, amp);
            Util.effect(m, PotionEffectType.STRENGTH, 60, amp);
        }
    }

    /** С киркой ломает блоки на пути к игроку. */
    static final class Miner extends MobClass {
        Miner() {
            super("zombie_miner", "Зомби-шахтёр", Z);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            EntityEquipment eq = m.getEquipment();
            eq.setItemInMainHand(new ItemStack(Material.IRON_PICKAXE));
            eq.setItemInMainHandDropChance(0f);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || m.getLocation().distanceSquared(t.getLocation()) < 4) return;
            if (!ready(m, "mine", now, cd(p, 1.2))) return;
            Util.mineToward(m, t, p.d(id, "max-hardness", 5.0), p.b(id, "drop-blocks", false));
        }
    }

    /** Строит столб к игроку наверху и мосты через пропасти (блоки временные). */
    static final class Builder extends MobClass {
        Builder() {
            super("zombie_builder", "Зомби-строитель", Z);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            if (!ready(m, "build", now, cd(p, 1.5))) return;
            Location ml = m.getLocation();
            Location tl = t.getLocation();
            double dy = tl.getY() - ml.getY();
            double hd = Math.hypot(tl.getX() - ml.getX(), tl.getZ() - ml.getZ());
            Material mat = Util.material(p.s(id, "block", "COBBLESTONE"), Material.COBBLESTONE);
            double life = p.d(id, "block-seconds", 20);

            if (dy >= 2 && hd < 5) {
                Block base = ml.getBlock();
                m.setVelocity(m.getVelocity().setY(0.55));
                m.getScheduler().runDelayed(p, task -> Util.placeTemp(p, base, mat, life), null, 7L);
            } else if (hd > 3 && dy > -2) {
                Vector d = Util.horizDir(ml, tl);
                Block under = ml.clone().add(d.getX() * 1.2, -1, d.getZ() * 1.2).getBlock();
                if (under.getType().isAir()) Util.placeTemp(p, under, mat, life);
            }
        }
    }

    /** Тяжёлая броня и почти не отбрасывается, но медленный. */
    static final class Tank extends MobClass {
        Tank() {
            super("zombie_tank", "Зомби-танк", Z);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            Util.armor(m, tier == Tier.ELITE ? "DIAMOND" : "IRON", tier == Tier.ELITE ? 2 : 0, 0.05f);
            m.getEquipment().setItemInOffHand(new ItemStack(Material.SHIELD));
            m.getEquipment().setItemInOffHandDropChance(0f);
            Util.attrSet(m, Attribute.KNOCKBACK_RESISTANCE, p.d(id, "knockback-resistance", 0.8));
            Util.attr(m, Attribute.MOVEMENT_SPEED, p.d(id, "speed-mult", 0.85));
        }
    }

    /** Призывает маленьких зомби-прислужников на короткое время. */
    static final class Necromancer extends MobClass {
        Necromancer() {
            super("zombie_necromancer", "Зомби-некромант", Z);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || m.getLocation().distanceSquared(t.getLocation()) > 400) return;
            if (!ready(m, "summon", now, cd(p, 15))) return;
            int count = p.i(id, "count", 2);
            long life = (long) (p.d(id, "minion-seconds", 30) * 20);
            for (int i = 0; i < count; i++) {
                Location l = m.getLocation().add(Util.rnd(-2, 2), 0, Util.rnd(-2, 2));
                if (!Util.owned(l)) continue;
                Zombie z = m.getWorld().spawn(l, Zombie.class, zz -> {
                    zz.setBaby();
                    zz.getPersistentDataContainer().set(p.keys().minion, PersistentDataType.BYTE, (byte) 1);
                    zz.setTarget(t);
                });
                z.getScheduler().runDelayed(p, task -> z.remove(), null, Math.max(1L, life));
            }
            m.getWorld().playSound(m.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1f, 1f);
        }
    }

    /** Укус накладывает голод и слабость. */
    static final class Infector extends MobClass {
        Infector() {
            super("zombie_infector", "Зомби-заразитель", Z);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            int ticks = (int) (p.d(id, "effect-seconds", 10) * 20);
            Util.effect(v, PotionEffectType.HUNGER, ticks, 1);
            Util.effect(v, PotionEffectType.WEAKNESS, ticks, 0);
        }
    }
}
