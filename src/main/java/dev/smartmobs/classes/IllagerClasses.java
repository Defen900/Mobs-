package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Evoker;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Illusioner;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vindicator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

public final class IllagerClasses {
    private IllagerClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new FireworkPillager(), new RaidCommander(), new IllusionTrickster(), new FangSummoner());
    }

    /** Мощные фейерверки из арбалета, держит дистанцию. */
    static final class FireworkPillager extends MobClass {
        FireworkPillager() {
            super("pillager_firework", "Разбойник-фейерверщик", EntityType.PILLAGER);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            m.getEquipment().setItemInMainHand(new ItemStack(Material.CROSSBOW));
            m.getEquipment().setItemInMainHandDropChance(0.05f);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < p.d(id, "retreat-distance", 7) && ready(m, "retreat", now, 1500)) {
                Util.moveAway(m, t.getLocation(), 8, 1.25);
            }
            if (d > 4 && d < 28 && m.hasLineOfSight(t) && ready(m, "rocket", now, cd(p, 6))) {
                Firework fw = m.getWorld().spawn(m.getEyeLocation(), Firework.class);
                FireworkMeta meta = fw.getFireworkMeta();
                int stars = Math.max(1, p.i(id, "stars", 3));
                for (int i = 0; i < stars; i++) {
                    meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                            .withColor(Color.RED, Color.ORANGE).withFade(Color.YELLOW).trail(true).build());
                }
                meta.setPower(1);
                fw.setFireworkMeta(meta);
                fw.setShooter(m);
                Vector v = Util.dir(m.getEyeLocation(), t.getEyeLocation()).multiply(1.6);
                fw.setShotAtAngle(true);
                fw.setVelocity(v);
                m.getWorld().playSound(m.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1f, 1f);
            }
        }
    }

    /** Усиливает ближайших разбойников и подзывает подкрепление. */
    static final class RaidCommander extends MobClass {
        RaidCommander() {
            super("raid_commander", "Командир налёта", EntityType.VINDICATOR);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            m.getEquipment().setItemInMainHand(Util.item(Material.IRON_AXE, null, 0));
            m.getEquipment().setItemInMainHandDropChance(0.05f);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || !ready(m, "rally", now, cd(p, 12))) return;
            for (Entity e : Util.nearbyOwned(m, 16, 8, 16)) {
                if (e instanceof Mob ally && (e instanceof Vindicator || e instanceof Pillager || e instanceof Evoker)) {
                    Util.effect(ally, PotionEffectType.STRENGTH, 200, 0);
                    Util.effect(ally, PotionEffectType.SPEED, 200, 0);
                    ally.setTarget(t);
                }
            }
            if (p.b(id, "call-reinforcements", true)) {
                Location l = m.getLocation().add(Util.rnd(-3, 3), 0, Util.rnd(-3, 3));
                if (Util.owned(l)) {
                    Vindicator v = m.getWorld().spawn(l, Vindicator.class, vv -> {
                        vv.getPersistentDataContainer().set(p.keys().minion, PersistentDataType.BYTE, (byte) 1);
                        vv.setTarget(t);
                    });
                    v.getScheduler().runDelayed(p, task -> v.remove(), null, 20L * 45);
                }
            }
            m.getWorld().playSound(m.getLocation(), Sound.EVENT_RAID_HORN, 2f, 1f);
        }
    }

    /** Ослепляет и создаёт двойников. */
    static final class IllusionTrickster extends MobClass {
        IllusionTrickster() {
            super("illusioner_trickster", "Иллюзор-обманщик", EntityType.ILLUSIONER);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || m.getLocation().distanceSquared(t.getLocation()) > 24 * 24) return;
            if (!ready(m, "blind", now, cd(p, 14))) return;
            Util.effect(t, PotionEffectType.BLINDNESS, 80, 0);
            int clones = p.i(id, "clones", 2);
            for (int i = 0; i < clones; i++) {
                Location l = m.getLocation().add(Util.rnd(-4, 4), 0, Util.rnd(-4, 4));
                if (!Util.owned(l)) continue;
                Illusioner c = m.getWorld().spawn(l, Illusioner.class, ci -> {
                    ci.getPersistentDataContainer().set(p.keys().minion, PersistentDataType.BYTE, (byte) 1);
                    ci.setHealth(1.0);
                    ci.setTarget(t);
                    ci.setSilent(true);
                });
                c.getScheduler().runDelayed(p, task -> c.remove(), null, 20L * 15);
            }
        }
    }

    /** Эвокер, который вызывает клыки волнами. */
    static final class FangSummoner extends MobClass {
        FangSummoner() {
            super("evoker_fangs", "Эвокер-призыватель", EntityType.EVOKER);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || !m.hasLineOfSight(t)) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d > 18 || !ready(m, "fangs", now, cd(p, 8))) return;
            Vector dir = Util.horizDir(m.getLocation(), t.getLocation());
            int waves = Math.max(1, p.i(id, "waves", 3));
            for (int w = 0; w < waves; w++) {
                final int step = w;
                m.getScheduler().runDelayed(p, task -> {
                    Location base = m.getLocation();
                    for (int i = 1; i <= 8; i++) {
                        Location l = base.clone().add(dir.clone().multiply(i * 1.4 + step * 0.4));
                        if (!Util.owned(l)) break;
                        m.getWorld().spawn(Util.safe(l), EvokerFangs.class, f -> f.setOwner((Evoker) m));
                    }
                }, null, 1L + w * 10L);
            }
        }
    }
}
