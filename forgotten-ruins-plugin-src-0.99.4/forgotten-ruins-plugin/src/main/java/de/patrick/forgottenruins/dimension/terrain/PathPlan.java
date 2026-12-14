package de.patrick.forgottenruins.dimension.terrain;

/**
 * H3 (0.13): Weg von der Ankunft zur Kathedrale. Er beginnt an der Hauptallee des Gartens (Sueden, x = 0) und laeuft in
 * einem weichen S-Bogen durch die Landschaft bis vor das Rueckkehrportal. Gelaende (flach, keine Teiche, keine Lava,
 * keine Saeulen, keine Baeume) und Bau (Pflaster, Laternen) richten sich beide nach dieser Linie.
 * Reine Rechnung ohne Paper.
 */
public final class PathPlan {

    /** Halbe Breite des Pflasters (5 breit). */
    public static final int HALF_WIDTH = 2;
    /** Bis hier ist der Boden neben dem Weg ganz flach, ab {@link #BLEND} wieder normal. */
    public static final double FLAT = 4;
    public static final double BLEND = 11;

    /** Beginn des Bogens: kurz vor dem Rand des Gartens (dort trifft er die Hauptallee). */
    public final int startZ;
    /** Ende des Bogens: kurz vor dem Ankunftspunkt. */
    public final int endZ;
    /** Groesster seitlicher Ausschlag. */
    public final double amplitude;

    /** Hier beginnt der Weg (Himmel: Ende des Vorplatzes, Hoelle: Ende des Statuenwegs am Haupttor). */
    private final int fromZ;

    public PathPlan(int arrivalZ) {
        this(arrivalZ, CathedralPlan.FORECOURT_END_Z);
    }

    public PathPlan(int arrivalZ, int fromZ) {
        this.fromZ = fromZ;
        this.startZ = CathedralPlan.GARDEN_R - 6;
        this.endZ = arrivalZ - 6;
        int len = Math.max(1, this.endZ - this.startZ);
        this.amplitude = Math.min(18, len / 7.0);
    }

    /** Mitte des Wegs bei z (x = 0 am Anfang und am Ende, dazwischen ein S-Bogen). */
    public double centerX(double z) {
        if (z <= this.startZ || z >= this.endZ) return 0;
        double t = (z - this.startZ) / (double) (this.endZ - this.startZ);
        // S-Bogen: einmal nach Osten, einmal nach Westen, an den Enden weich auslaufend
        double taper = Math.sin(Math.PI * t);
        return this.amplitude * Math.sin(2 * Math.PI * t) * taper;
    }

    /** Waagrechter Abstand zum Rand des Pflasters (0 = darauf). Gilt vom Garten bis zur Ankunft. */
    public double distance(int x, int z) {
        double dz = 0;
        if (z < this.fromZ) dz = this.fromZ - z;
        else if (z > this.endZ + 6) dz = z - (this.endZ + 6);
        double dx = Math.max(0, Math.abs(x - centerX(Math.min(Math.max(z, this.startZ), this.endZ))) - HALF_WIDTH);
        return Math.hypot(dx, dz);
    }

    /** 1 auf und dicht neben dem Weg, 0 weiter weg. */
    public double flatness(int x, int z) {
        return Noise2D.falloff(distance(x, z), FLAT, BLEND);
    }
}
