package dev.smartmobs;

public enum Tier {
    NORMAL,
    HARDENED,
    ELITE;

    public String key() {
        return name().toLowerCase();
    }

    public static Tier parse(String s, Tier def) {
        if (s == null) return def;
        for (Tier t : values()) {
            if (t.name().equalsIgnoreCase(s)) return t;
        }
        return def;
    }
}
