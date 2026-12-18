package de.patrick.forgottenruins.site;

import org.bukkit.World;

import java.util.logging.Logger;

/**
 * 0.34 (Weltgenerierung): Gelaende des Nethers direkt aus dem Rauschen des Weltgenerators, ohne Chunks zu laden oder
 * zu erzeugen. Damit steht der Plan eines Ortes (Stelle, Hoehe, Drehung) fest, bevor es einen einzigen Block gibt, und
 * jeder Chunk kann spaeter seinen eigenen Ausschnitt setzen (wie bei Doerfern).
 * <p>
 * Die Paper-API bietet dafuer nichts; die Umsetzung steckt in {@link NoiseNetherTerrain} (Minecraft-Interna ueber
 * Reflexion, ohne paperweight). Schlaegt sie fehl, plant der Planer ohne Gelaendewissen (feste Hoehe aus dem Seed, Gewoelbe wird
 * ausgehoehlt). Hoehlen der Carver und Features (Pilze, Glowstone) kennt das Rauschen nicht; die regelt der Bau je
 * Spalte.
 */
public interface NetherTerrain {

    /** Eine Spalte von {@code minY} bis {@code minY + solid.length - 1}. */
    record Column(int minY, boolean[] solid, boolean[] lava) {
        public boolean solid(int y) {
            int i = y - this.minY;
            return i >= 0 && i < this.solid.length && this.solid[i];
        }

        public boolean lava(int y) {
            int i = y - this.minY;
            return i >= 0 && i < this.lava.length && this.lava[i];
        }

        /** Weder Fels noch Lava. Ausserhalb der Spalte: Fels (Grundgestein). */
        public boolean air(int y) {
            int i = y - this.minY;
            return i >= 0 && i < this.solid.length && !this.solid[i] && !this.lava[i];
        }
    }

    /** Spalte bei (x, z). Threadsicher, darf auf Generierungs-Threads laufen. Null bei einem Fehler. */
    Column column(int x, int z);

    /** Kurzbeschreibung fuer das Log. */
    String describe();

    /**
     * 0.35 (Oberwelt): Gelaendehoehe ohne ganze Spalte, schneller. {oberster fester Block, oberster Block mit Wasser}
     * (gleich, wenn kein Wasser darueber steht), oder null bei einem Fehler. Threadsicher.
     */
    default int[] surface(int x, int z) {
        return null;
    }

    /** Gelaende-Abfrage fuer diese Welt, oder null (dann plant der Planer ohne Gelaende). */
    static NetherTerrain create(World w, Logger log) {
        try {
            NetherTerrain t = new NoiseNetherTerrain(w);
            Column probe = t.column(0, 0);
            if (probe == null) throw new IllegalStateException("Probe-Spalte leer");
            return t;
        } catch (Throwable e) {
            log.warning("Nether-Gelände aus dem Weltgenerator nicht verfügbar (" + e.getClass().getSimpleName() + ": " + e.getMessage()
                    + "). Nether-Orte werden ohne Geländewissen geplant: feste Höhe, Gewölbe ausgehöhlt.");
            return null;
        }
    }
}
