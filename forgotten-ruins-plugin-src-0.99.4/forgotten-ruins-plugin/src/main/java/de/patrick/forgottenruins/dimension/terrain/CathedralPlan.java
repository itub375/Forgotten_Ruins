package de.patrick.forgottenruins.dimension.terrain;

/**
 * Grundriss der Kathedrale in der Mitte beider Dimensionen (Koordinaten relativ zur Weltmitte 0 / 0, Norden = -z).
 * Eine gotische Kathedrale als lateinisches Kreuz nach Vorbildern wie Amiens, Chartres und Laon, mit der Westfassade
 * nach Sueden zur Ankunft hin:
 *
 * <pre>
 *                    N
 *              .-^-^-^-^-.          Kapellenkranz (5 Kapellen)
 *            /  Chorumgang \
 *           |   (  Apsis  ) |       Arena fuer den Bosskampf (seit 0.59):
 *           |  |   Chor    ||        der ganze Innenraum, Tore = Kathedralentore
 *   +-------+--+-----------+--+-------+
 *   | Quer- |    Vierung      | haus  |   Querhaus mit Rosetten an beiden Enden, Vierungsturm
 *   +-------+--+-----------+--+-------+   (Lettner entfernt, 0.59)
 *           |  |           |  |
 *           |  | Langhaus  |  |        Mittelschiff mit zwei Seitenschiffen, 7 Joche,
 *           |  |           |  |        Strebebogen, Fialen
 *       [Turm] [  Fassade  ] [Turm]    Westfassade: 3 Portale, Koenigsgalerie, Rosette, 2 Tuerme
 *            [  Freitreppe  ]
 *         [     Vorplatz      ]
 *                    S
 * </pre>
 * Das Gelaende richtet sich danach: Unter dem Grundriss und einem Rand ist der Boden flach, dort wachsen keine Baeume,
 * liegen keine Teiche, Lavarinnen oder Saeulen und ziehen keine Wolken durch.
 */
public final class CathedralPlan {

    private CathedralPlan() {}

    /** Mittelschiff: Arkadenpfeiler bei |x| = 11, Seitenschiff bis zur Aussenmauer |x| = 21, Strebepfeiler bis 27. */
    public static final int MAIN_HALF = 11;
    public static final int AISLE_HALF = 21;
    public static final int BUTTRESS_HALF = 27;
    /** Joche alle 6 Bloecke, Jochlinien bei z = 4 + 6k. */
    public static final int BAY = 6;

    /** Westfassade (Sueden): Vorderkante, Tuerme |x| 13..27 von z = 32 bis 46. */
    public static final int FACADE_Z = 46;
    public static final int TOWER_Z0 = 32;
    /** Langhaus endet an der Vierung. SCREEN_Z: dort stand bis 0.58 der Lettner (nur noch als Grenze fuer Ophaniel). */
    public static final int CROSSING_Z1 = -2;
    public static final int CROSSING_Z0 = -26;
    public static final int SCREEN_Z = -3;
    /** Querhaus: Arme bis |x| = 45. */
    public static final int TRANSEPT_HALF = 45;
    /** Chor endet bei z = -56, dort Mitte von Apsis und Chorumgang. */
    public static final int APSE_Z = -56;
    public static final int AMBULATORY_R = 21;
    /** Kapellenkranz: Kapellen auf Radius 25, je Radius 6. */
    public static final int CHAPEL_RING = 25;
    public static final int CHAPEL_R = 6;

    /** Freitreppe und Vorplatz. */
    public static final int STEPS_END_Z = 50;
    public static final int FORECOURT_HALF_WIDTH = 24;
    public static final int FORECOURT_END_Z = 66;

    /** Hoechster Punkt (Turmhelme) ueber dem Boden, fuer Wolken und Platzbedarf. */
    public static final int MAX_HEIGHT = 114;

    /** Bis zu diesem Abstand vom Grundriss ist der Boden ganz flach. */
    public static final double FLAT_MARGIN = 6;
    /** Ab hier hat das Gelaende wieder seine normale Form. */
    public static final double BLEND_MARGIN = 18;

    /** Mitte der Arena (fuer die Rueckkehr nach einem Kampf, Teil 6.4): Chormitte. */
    public static final int ARENA_Z = -36;
    /** Fuer Beschreibungen: Breite der Arena. */
    public static final int ARENA_RADIUS = 20;

    /**
     * Garten um die Kathedrale (Himmel: Barockgarten, Hoelle: Hoellengarten): ein Kreis mit diesem Radius um die
     * Weltmitte. Er bleibt innerhalb der Insel bzw. der Kesselmauern, die Ankunft liegt knapp dahinter.
     */
    public static final int GARDEN_R = 100;

    /** Abstand vom Garten (0 = darin). */
    public static double gardenDistance(int x, int z) {
        return Math.max(0, Math.hypot(x, z) - GARDEN_R);
    }

    /** Abstand eines Punkts vom Grundriss (0 = darauf). */
    public static double distance(int x, int z) {
        double body = rectDistance(x, z, BUTTRESS_HALF, APSE_Z, FACADE_Z + 1);
        double transept = rectDistance(x, z, TRANSEPT_HALF + 3, CROSSING_Z0 - 4, CROSSING_Z1 + 4);
        double apse = Math.max(0, Math.hypot(x, z - APSE_Z) - (CHAPEL_RING + CHAPEL_R + 2));
        double steps = rectDistance(x, z, 16, FACADE_Z, STEPS_END_Z);
        double court = rectDistance(x, z, FORECOURT_HALF_WIDTH, STEPS_END_Z, FORECOURT_END_Z);
        return Math.min(Math.min(body, transept), Math.min(apse, Math.min(steps, court)));
    }

    private static double rectDistance(int x, int z, int halfWidth, int z0, int z1) {
        double dx = Math.max(0, Math.abs(x) - halfWidth);
        double dz = Math.max(0, Math.max(z0 - z, z - z1));
        return Math.hypot(dx, dz);
    }

    /** 1 auf dem Grundriss und dem Rand, 0 weiter weg, weich dazwischen. */
    public static double flatness(int x, int z) {
        return Noise2D.falloff(distance(x, z), FLAT_MARGIN, BLEND_MARGIN);
    }

    /**
     * Liegt diese Stelle in der Arena? Seit 0.59 (AR8) ist das der ganze Innenraum: Langhaus mit Seitenschiffen bis an
     * die Fassade, die Erdgeschosse der Westtuerme (hinter den Turmportalen), Vierung und Querhaus bis an die
     * Querhausportale, Chor und Chorumgang. Die Kathedralentore sind die Arenatore.
     */
    public static boolean inArena(double x, double z) {
        double ax = Math.abs(x);
        if (ax <= AISLE_HALF - 1 && z >= APSE_Z && z <= FACADE_Z - 6) return true;                 // Langhaus, Chor
        if (ax >= 13 && ax <= BUTTRESS_HALF - 2 && z >= TOWER_Z0 + 2 && z <= FACADE_Z - 2) return true;   // Turmhallen
        if (ax <= TRANSEPT_HALF - 2 && z >= CROSSING_Z0 + 1 && z <= CROSSING_Z1 - 1) return true;   // Querhaus
        return z < APSE_Z && Math.hypot(x, z - APSE_Z) <= AMBULATORY_R - 1;
    }

    /** Kapellenkranz (wie im Bau): Mittelpunkte auf CHAPEL_RING um die Apsis, in diesen Richtungen (Grad). */
    public static final double[] CHAPEL_ANGLES = {198, 234, 270, 306, 342};

    /** 0.65.1: Liegt die Stelle in einer der runden Kapellen im Norden? */
    public static boolean inChapel(double x, double z) {
        if (z >= APSE_Z) return false;
        for (double c : CHAPEL_ANGLES) {
            double cx = Math.cos(Math.toRadians(c)) * CHAPEL_RING, cz = APSE_Z + Math.sin(Math.toRadians(c)) * CHAPEL_RING;
            if (Math.hypot(x - cx, z - cz) <= CHAPEL_R + 0.5) return true;
        }
        return false;
    }
}
