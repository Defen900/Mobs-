package dev.smartmobs;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Потокобезопасные кулдауны способностей (Folia: разные регионы работают в разных потоках). */
public final class Cooldowns {
    private static final ConcurrentHashMap<String, Long> LAST = new ConcurrentHashMap<>();

    private Cooldowns() {
    }

    /** Возвращает true и запускает кулдаун, если способность готова. */
    public static boolean ready(UUID id, String key, long now, long cooldownMs) {
        String k = id + ":" + key;
        Long last = LAST.get(k);
        if (last != null && now - last < cooldownMs) return false;
        LAST.put(k, now);
        return true;
    }

    public static void clear(UUID id) {
        String prefix = id + ":";
        LAST.keySet().removeIf(k -> k.startsWith(prefix));
    }
}
