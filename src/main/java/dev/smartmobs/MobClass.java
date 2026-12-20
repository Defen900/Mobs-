package dev.smartmobs;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.EnumSet;
import java.util.Set;

/** Базовый класс «класса моба». Все методы вызываются в потоке региона, которому принадлежит моб. */
public abstract class MobClass {
    public final String id;
    public final String name;
    private final EntityType primary;
    private final Set<EntityType> types;

    protected MobClass(String id, String name, EntityType... types) {
        this.id = id;
        this.name = name;
        this.primary = types[0];
        this.types = EnumSet.noneOf(EntityType.class);
        for (EntityType t : types) this.types.add(t);
    }

    public EntityType primary() {
        return primary;
    }

    public boolean allows(EntityType t) {
        return types.contains(t);
    }

    /** true, если tick() нужен даже когда рядом нет игроков (телепорт, возврат предмета, частицы). */
    public boolean idleTick() {
        return false;
    }

    /** Один раз при назначении класса: экипировка, эффекты, атрибуты. */
    public void apply(Mob m, Tier tier, SmartMobsPlugin p) {
    }

    /** Периодический ИИ. t — ближайший игрок (может быть null, если idleTick() = true). */
    public void tick(Mob m, Player t, SmartMobsPlugin p, long now) {
    }

    public void onAttack(Mob m, LivingEntity victim, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
    }

    public void onHurt(Mob m, EntityDamageByEntityEvent e, SmartMobsPlugin p) {
    }

    public void onDeath(Mob m, EntityDeathEvent e, SmartMobsPlugin p) {
    }

    protected boolean ready(Mob m, String key, long now, long cooldownMs) {
        return Cooldowns.ready(m.getUniqueId(), id + ":" + key, now, cooldownMs);
    }

    protected long cd(SmartMobsPlugin p, double defSeconds) {
        return (long) (p.d(id, "cooldown", defSeconds) * 1000.0);
    }
}
