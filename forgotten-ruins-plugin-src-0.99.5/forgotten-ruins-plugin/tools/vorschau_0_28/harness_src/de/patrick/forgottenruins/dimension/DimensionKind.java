package de.patrick.forgottenruins.dimension;

import java.util.Locale;

/** Die beiden Dimensionen aus Phase 6. */
public enum DimensionKind {
    HEAVEN("heaven", "Himmel", "forgotten_ruins_heaven2", "minecraft:cherry_grove"),
    HELL("hell", "Hölle", "forgotten_ruins_hell2", "minecraft:crimson_forest");

    private final String id;
    private final String displayName;
    private final String defaultWorldName;
    private final String defaultBiome;

    DimensionKind(String id, String displayName, String defaultWorldName, String defaultBiome) {
        this.id = id;
        this.displayName = displayName;
        this.defaultWorldName = defaultWorldName;
        this.defaultBiome = defaultBiome;
    }

    public String id() { return this.id; }
    public String displayName() { return this.displayName; }
    public String defaultWorldName() { return this.defaultWorldName; }
    public String defaultBiome() { return this.defaultBiome; }

    /** Abschnitt in der config.yml, z. B. {@code dimensions.heaven}. */
    public String configPath() { return "dimensions." + this.id; }

    /** Name der Welt bis 0.12 (300er-Welten). Ab 0.13 entstehen neue, groessere Welten unter neuem Namen. */
    public String legacyWorldName() { return this == HEAVEN ? "forgotten_ruins_heaven" : "forgotten_ruins_hell"; }

    public static DimensionKind byId(String id) {
        String s = id.toLowerCase(Locale.ROOT);
        for (DimensionKind k : values()) {
            if (k.id.equals(s)) return k;
        }
        if (s.equals("himmel")) return HEAVEN;
        if (s.equals("hoelle") || s.equals("hölle")) return HELL;
        throw new IllegalArgumentException(id);
    }
}
