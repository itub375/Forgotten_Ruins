package de.patrick.forgottenruins.site;

import org.bukkit.World;

import java.util.Locale;

/**
 * Roadmap GR3: Welt, in der ein Ort steht. Wird beim Anlegen in {@link SiteData#realm} gespeichert, damit Ortssuche,
 * Karten und die Figurenregel (GR2) nicht jedes Mal die Welt fragen muessen.
 */
public enum Realm {
    OVERWORLD,
    NETHER,
    /** Ende, Himmel, Hoelle und alles andere: dort gelten keine Orts-Regeln. */
    OTHER;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String displayName() {
        return switch (this) {
            case OVERWORLD -> "Oberwelt";
            case NETHER -> "Nether";
            default -> "andere Welt";
        };
    }

    public static Realm of(World w) {
        if (w == null) return OTHER;
        return switch (w.getEnvironment()) {
            case NORMAL -> isPluginDimension(w) ? OTHER : OVERWORLD;
            case NETHER -> isPluginDimension(w) ? OTHER : NETHER;
            default -> OTHER;
        };
    }

    /** Gespeicherter Wert, sonst aus der Welt (alte Orte ohne Eintrag). */
    public static Realm of(String stored, World fallback) {
        if (stored != null) {
            for (Realm r : values()) if (r.id().equals(stored)) return r;
        }
        return of(fallback);
    }

    /** Himmel und Hoelle des Plugins sind eigene Welten (Namen aus dem DimensionManager). */
    private static boolean isPluginDimension(World w) {
        String n = w.getName().toLowerCase(Locale.ROOT);
        return n.startsWith("forgotten_ruins_heaven") || n.startsWith("forgotten_ruins_hell");
    }
}
