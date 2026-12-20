package dev.smartmobs;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;

public final class MobListener implements Listener {
    private final SmartMobsPlugin plugin;

    public MobListener(SmartMobsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!(e.getEntity() instanceof Mob mob)) return;
        CreatureSpawnEvent.SpawnReason reason = e.getSpawnReason();
        Location loc = e.getLocation();
        // Назначаем на следующем тике региона, когда моб уже добавлен в мир.
        Bukkit.getRegionScheduler().run(plugin, loc, task -> plugin.manager().onSpawn(mob, reason));
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en instanceof Mob m) plugin.manager().resume(m);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (damager instanceof Mob attacker && e.getEntity() instanceof LivingEntity victim) {
            MobClass c = plugin.manager().classOf(attacker);
            if (c != null) c.onAttack(attacker, victim, e, plugin);
        }
        if (e.getEntity() instanceof Mob hurt) {
            MobClass c = plugin.manager().classOf(hurt);
            if (c != null) c.onHurt(hurt, e, plugin);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (e.getEntity() instanceof Mob m) {
            MobClass c = plugin.manager().classOf(m);
            if (c != null) c.onDeath(m, e, plugin);
            Cooldowns.clear(m.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(plugin.keys().noBlocks, PersistentDataType.BYTE)) {
            e.blockList().clear();
        }
    }
}
