package dev.smartmobs.classes;

import dev.smartmobs.MobClass;
import dev.smartmobs.SmartMobsPlugin;
import dev.smartmobs.Tier;
import dev.smartmobs.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class MiscClasses {
    private MiscClasses() {
    }

    public static List<MobClass> all() {
        return List.of(new EndermanTeleporter(), new EndermanThief(), new WitchAlchemist(),
                new PhantomDiver(), new DrownedPuller(), new BlazeStorm(),
                new BruteBreaker(), new WitherDecay());
    }

    /** С небольшим шансом телепортируется к случайному игроку. */
    static final class EndermanTeleporter extends MobClass {
        EndermanTeleporter() {
            super("enderman_teleporter", "Эндермен-телепортёр", EntityType.ENDERMAN);
        }

        @Override
        public boolean idleTick() {
            return true;
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            long interval = (long) (p.d(id, "check-seconds", 10) * 1000.0);
            if (!ready(m, "roll", now, interval)) return;
            if (ThreadLocalRandom.current().nextDouble() >= p.d(id, "chance", 0.05)) return;

            List<Player> players = new ArrayList<>(m.getWorld().getPlayers());
            if (players.isEmpty()) return;
            Player target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            double offset = p.d(id, "arrive-distance", 3.0);

            // Читаем позицию игрока в потоке его региона, затем переносим моба асинхронно.
            target.getScheduler().run(p, task -> {
                if (!Util.valid(target)) return;
                Location l = target.getLocation();
                double a = Util.rnd(0, Math.PI * 2);
                Location dest = l.clone().add(Math.cos(a) * offset, 0, Math.sin(a) * offset);
                dest.setDirection(l.toVector().subtract(dest.toVector()));
                m.teleportAsync(dest).thenAccept(ok -> {
                    if (ok && m.isValid()) {
                        m.getScheduler().run(p, tk -> {
                            m.setTarget(target);
                            m.getWorld().playSound(m.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
                        }, null);
                    }
                });
            }, null);
        }
    }

    /** Крадёт предмет из руки и убегает. Предмет можно вернуть, убив эндермена. */
    static final class EndermanThief extends MobClass {
        EndermanThief() {
            super("enderman_thief", "Эндермен-вор", EntityType.ENDERMAN);
        }

        @Override
        public boolean idleTick() {
            return true;
        }

        private boolean carrying(Mob m, SmartMobsPlugin p) {
            return m.getPersistentDataContainer().has(p.keys().stolen, PersistentDataType.BYTE_ARRAY);
        }

        private boolean blacklisted(ItemStack it, SmartMobsPlugin p) {
            String n = it.getType().name();
            if (n.endsWith("SHULKER_BOX")) return true;
            return p.getConfig().getStringList("classes." + id + ".blacklist").contains(n);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            PersistentDataContainer pdc = m.getPersistentDataContainer();
            if (carrying(m, p)) {
                Long at = pdc.get(p.keys().stolenAt, PersistentDataType.LONG);
                long hold = (long) (p.d(id, "hold-minutes", 5) * 60000.0);
                if (at != null && now - at >= hold) {
                    ItemStack it = take(m, p);
                    if (it != null) m.getWorld().dropItemNaturally(m.getLocation(), it);
                    return;
                }
                // Убегаем от игрока.
                m.setTarget(null);
                if (t != null && m.getLocation().distanceSquared(t.getLocation()) < 18 * 18
                        && ready(m, "flee", now, 1000)) {
                    Util.moveAway(m, t.getLocation(), 14, 1.5);
                }
                return;
            }
            // Сам идёт на игрока, если рядом.
            if (t != null && p.b(id, "aggressive", true) && m.getTarget() == null
                    && m.getLocation().distanceSquared(t.getLocation()) < 16 * 16) {
                m.setTarget(t);
            }
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            if (!(v instanceof Player pl) || carrying(m, p)) return;
            ItemStack hand = pl.getInventory().getItemInMainHand();
            if (hand.getType().isAir() || blacklisted(hand, p)) return;
            long now = System.currentTimeMillis();
            if (!ready(m, "steal", now, cd(p, 20))) return;
            if (ThreadLocalRandom.current().nextDouble() >= p.d(id, "steal-chance", 0.6)) return;

            PersistentDataContainer pdc = m.getPersistentDataContainer();
            pdc.set(p.keys().stolen, PersistentDataType.BYTE_ARRAY, hand.serializeAsBytes());
            pdc.set(p.keys().stolenAt, PersistentDataType.LONG, now);
            pl.getInventory().setItemInMainHand(null);
            m.setTarget(null);
            m.getWorld().playSound(m.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 1f, 1.4f);
            pl.sendMessage("Эндермен-вор утащил ваш предмет! Убейте его, чтобы вернуть.");
            if (m instanceof Enderman en) en.setCarriedBlock(Material.GOLD_BLOCK.createBlockData());
        }

        @Override
        public void onDeath(Mob m, EntityDeathEvent e, SmartMobsPlugin p) {
            ItemStack it = take(m, p);
            if (it != null) e.getDrops().add(it);
        }

        /** Достаёт украденный предмет из метаданных моба и очищает их. */
        private ItemStack take(Mob m, SmartMobsPlugin p) {
            PersistentDataContainer pdc = m.getPersistentDataContainer();
            byte[] data = pdc.get(p.keys().stolen, PersistentDataType.BYTE_ARRAY);
            pdc.remove(p.keys().stolen);
            pdc.remove(p.keys().stolenAt);
            if (m instanceof Enderman en) en.setCarriedBlock(null);
            if (data == null) return null;
            try {
                return ItemStack.deserializeBytes(data);
            } catch (Throwable ex) {
                p.getLogger().warning("Не удалось восстановить украденный предмет: " + ex);
                return null;
            }
        }
    }

    /** Кидает усиленные зелья и лечит союзников. */
    static final class WitchAlchemist extends MobClass {
        WitchAlchemist() {
            super("witch_alchemist", "Ведьма-алхимик", EntityType.WITCH);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            if (ready(m, "heal", now, cd(p, 10))) {
                for (Entity e : Util.nearbyOwned(m, 10, 5, 10)) {
                    if (e instanceof Monster ally && ally != m) {
                        Util.effect(ally, PotionEffectType.REGENERATION, 100, 1);
                    }
                }
            }
            double d = m.getLocation().distance(t.getLocation());
            if (d > 4 && d < 16 && m.hasLineOfSight(t) && ready(m, "potion", now, 6000)) {
                ItemStack potion = new ItemStack(Material.SPLASH_POTION);
                PotionMeta meta = (PotionMeta) potion.getItemMeta();
                PotionType[] pool = {PotionType.STRONG_HARMING, PotionType.STRONG_POISON, PotionType.STRONG_SLOWNESS};
                meta.setBasePotionType(pool[ThreadLocalRandom.current().nextInt(pool.length)]);
                potion.setItemMeta(meta);
                Vector v = Util.dir(m.getEyeLocation(), t.getLocation().add(0, 1, 0)).multiply(0.9).add(new Vector(0, 0.2, 0));
                ThrownPotion tp = m.launchProjectile(ThrownPotion.class, v);
                tp.setItem(potion);
            }
        }
    }

    /** Быстрое пике на игрока с повышенным уроном. */
    static final class PhantomDiver extends MobClass {
        PhantomDiver() {
            super("phantom_diver", "Фантом-пикировщик", EntityType.PHANTOM);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d < 4 || d > 20 || !ready(m, "dive", now, cd(p, 5))) return;
            Vector v = Util.dir(m.getLocation(), t.getEyeLocation()).multiply(p.d(id, "dive-speed", 1.5));
            m.setVelocity(v);
            m.setTarget(t);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            e.setDamage(e.getDamage() * p.d(id, "damage-mult", 1.4));
        }
    }

    /** Утаскивает игрока под воду. */
    static final class DrownedPuller extends MobClass {
        DrownedPuller() {
            super("drowned_puller", "Утопленник-тянущий", EntityType.DROWNED);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || !Util.owned(t)) return;
            if (m.getLocation().distanceSquared(t.getLocation()) > 25) return;
            boolean water = t.getLocation().getBlock().getType() == Material.WATER
                    || t.getLocation().subtract(0, 1, 0).getBlock().getType() == Material.WATER;
            if (!water || !ready(m, "pull", now, cd(p, 4))) return;
            t.setVelocity(new Vector(0, -p.d(id, "pull-speed", 0.7), 0));
        }
    }

    /** Веер огненных шаров. */
    static final class BlazeStorm extends MobClass {
        BlazeStorm() {
            super("blaze_storm", "Блейз-огненный шторм", EntityType.BLAZE);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || !m.hasLineOfSight(t)) return;
            double d = m.getLocation().distance(t.getLocation());
            if (d > 24 || !ready(m, "storm", now, cd(p, 6))) return;
            Vector base = Util.dir(m.getEyeLocation(), t.getEyeLocation());
            int n = Math.max(3, p.i(id, "fireballs", 5));
            for (int i = 0; i < n; i++) {
                double ang = (i - (n - 1) / 2.0) * 0.18;
                double cos = Math.cos(ang);
                double sin = Math.sin(ang);
                Vector v = new Vector(base.getX() * cos - base.getZ() * sin, base.getY(),
                        base.getX() * sin + base.getZ() * cos).multiply(1.1);
                m.launchProjectile(SmallFireball.class, v);
            }
        }
    }

    /** Подбрасывает игрока и ломает блоки на пути. */
    static final class BruteBreaker extends MobClass {
        BruteBreaker() {
            super("brute_breaker", "Брют-разрушитель", EntityType.PIGLIN_BRUTE);
        }

        @Override
        public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
            if (t == null || m.getLocation().distanceSquared(t.getLocation()) < 4) return;
            if (!ready(m, "break", now, cd(p, 1.5))) return;
            Util.mineToward(m, t, p.d(id, "max-hardness", 6.0), false);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            if (!ready(m, "toss", System.currentTimeMillis(), 8000)) return;
            v.setVelocity(v.getVelocity().add(new Vector(0, p.d(id, "toss-power", 1.1), 0)));
            v.getWorld().spawnParticle(Particle.CRIT, v.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.1);
        }
    }

    /** Накладывает иссушение. */
    static final class WitherDecay extends MobClass {
        WitherDecay() {
            super("wither_skeleton_decay", "Иссушитель-скелет", EntityType.WITHER_SKELETON);
        }

        @Override
        public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
            Util.permEffect(m, PotionEffectType.STRENGTH, 0);
        }

        @Override
        public void onAttack(Mob m, LivingEntity v, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
            Util.effect(v, PotionEffectType.WITHER, (int) (p.d(id, "wither-seconds", 8) * 20), 1);
        }
    }
}
