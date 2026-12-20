package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

public final class SkeletonClasses {
    private SkeletonClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new Sniper(), new FireArcher(), new Duelist(), new Tactician(), new Ghost());
    }

    private static final EntityType[] S = {EntityType.SKELETON, EntityType.STRAY};

    private static void bow(Mob m, Enchantment e1, int l1) {
        EntityEquipment eq = m.getEquipment();
        ItemStack bow = Util.item(Material.BOW, e1, l1);
        eq.setItemInMainHand(bow);
        eq.setItemInMainHandDropChance(0.05f);
    }

    /** Долго целится, бьёт издалека, цель подсвечивается. */
    static final class Sniper extends MobClass {
        Sniper() {
            super("skeleton_sniper", "Скелет-снайпер", S);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            bow(m, Enchantment.POWER, 3);
            Util.attrSet(m, Attribute.FOLLOW_RANGE, p.d(id, "follow-range", 64));
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < p.d(id, "min-distance", 12) || d > p.d(id, "max-distance", 48)) return;
            if (!m.hasLineOfSight(t)) return;
            if (!ready(m, "shot", now, cd(p, 3.5))) return;
            if (p.b(id, "glow-target", true)) Util.effect(t, PotionEffectType.GLOWING, 60, 0);
            Util.shootArrow(m, t, p.d(id, "arrow-speed", 3.2), 0.0, true, true);
        }
    }

    /** Огненные стрелы. */
    static final class FireArcher extends MobClass {
        FireArcher() {
            super("skeleton_fire", "Огненный скелет", S);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            ItemStack b = Util.item(Material.BOW, Enchantment.FLAME, 1);
            b.addUnsafeEnchantment(Enchantment.POWER, tier == Tier.NORMAL ? 1 : 2);
            m.getEquipment().setItemInMainHand(b);
            m.getEquipment().setItemInMainHandDropChance(0.05f);
            Util.permEffect(m, PotionEffectType.FIRE_RESISTANCE, 0);
        }
    }

    /** Меч и щит: ближний бой. */
    static final class Duelist extends MobClass {
        Duelist() {
            super("skeleton_duelist", "Скелет-дуэлянт", S);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            EntityEquipment eq = m.getEquipment();
            eq.setItemInMainHand(Util.item(Material.IRON_SWORD, Enchantment.SHARPNESS, tier == Tier.NORMAL ? 1 : 3));
            eq.setItemInOffHand(new ItemStack(Material.SHIELD));
            eq.setItemInMainHandDropChance(0.05f);
            eq.setItemInOffHandDropChance(0f);
            Util.permEffect(m, PotionEffectType.RESISTANCE, 0);
            Util.attr(m, Attribute.MOVEMENT_SPEED, p.d(id, "speed-mult", 1.2));
        }
    }

    /** Отступает, когда игрок близко, и стреляет залпом из трёх стрел. */
    static final class Tactician extends MobClass {
        Tactician() {
            super("skeleton_tactician", "Скелет-тактик", S);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            bow(m, Enchantment.POWER, 2);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < p.d(id, "retreat-distance", 6) && ready(m, "retreat", now, 1000)) {
                Util.moveAway(m, t.getLocation(), 8, 1.3);
                return;
            }
            if (d >= 6 && d <= 25 && m.hasLineOfSight(t) && ready(m, "volley", now, cd(p, 7))) {
                for (int i = 0; i < 3; i++) {
                    Util.shootArrow(m, t, 2.4, 0.08, false, true);
                }
            }
        }
    }

    /** Почти невидим, виден только дым. */
    static final class Ghost extends MobClass {
        Ghost() {
            super("skeleton_ghost", "Скелет-призрак", S);
        }

        @Override
        public boolean idleTick() {
            return true;
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            Util.permEffect(m, PotionEffectType.INVISIBILITY, 0);
            m.getEquipment().setHelmet(null);
            m.getEquipment().setChestplate(null);
            m.getEquipment().setLeggings(null);
            m.getEquipment().setBoots(null);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            m.getWorld().spawnParticle(Particle.SMOKE, m.getLocation().add(0, 1, 0), 4, 0.25, 0.5, 0.25, 0.01);
        }
    }
}
