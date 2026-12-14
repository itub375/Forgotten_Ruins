package de.patrick.forgottenruins.gate;

import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.List;

import static de.patrick.forgottenruins.gate.GateBuilder.data;
import static de.patrick.forgottenruins.gate.GateBuilder.free;
import static de.patrick.forgottenruins.gate.GateBuilder.hang;
import static de.patrick.forgottenruins.gate.GateBuilder.hash;
import static de.patrick.forgottenruins.gate.GateBuilder.set;
import static de.patrick.forgottenruins.gate.GateBuilder.setData;

/**
 * Phase 5 (NE6), neu in SH26 (0.56): das Hoellentor im Nether, Gegenstueck zur Himmelsinsel.
 * <p>
 * Eine schwebende, runde Felsinsel in einer grossen Hoehle: oben Netherrack mit Karmesin-Nyzel, in der Mitte ein runder
 * Platz aus Schwarzsteinziegeln. Darauf ein umgedrehtes Pentagramm in einem Kreis (rote Netherziegel), von dort je ein
 * Pfad zu den 7 Sockeln im Kreis (Behemoth im Norden), um jeden Sockel ein roter Kreis, aussen die Feuerschalen.
 * <b>Kein Tor, keine Treppe.</b> Unter dem Kreis liegt verborgen der Schlund: Trichter, Schacht, zwei Lavafaelle und
 * ganz unten ein Lavastrudel. Beim Oeffnen bricht alles innerhalb des Kreises ein ({@link #pitCells}); wer hineinspringt,
 * faellt in die Hoelle. Unten laeuft die Insel als zerklueftete Felsspitze aus.
 * <p>
 * Torstelle (gx, gz) am Suedrand wie beim Himmelstor; Mitte des Schlunds bei gz - 16 ({@link #centerZ}), F = Laufhoehe.
 * <p>
 * Findet sich keine Hoehle, die gross genug ist, steht die Insel auf einem Felsstiel ({@link #anchor}) oder lehnt an
 * der Hoehlenwand; frei schweben muss sie nicht.
 */
final class HellIsland {

    private HellIsland() {
    }

    /** Halbachsen der Insel (Ost-West, Nord-Sued); SH26: rund um den Schlund. */
    static final int RX = 25, RZ = 25;
    /** So tief reicht die Felsspitze unter der Laufhoehe (Mitte); SH26: tief genug fuer Schacht und Lavakessel. */
    static final int DEPTH = 30;

    /** SH26: Mitte der Insel = Mitte des Schlunds (= Mitte des alten Halbkreises). */
    static int centerZ(int gz) {
        return gz + GateBuilder.PLAZA_DZ;
    }

    // ---------------------------------------------------------------- SH26: Schlund mit Pentagramm

    /** Radius der Sockel (Mitte des Podests) um die Mitte des Schlunds. */
    static final double R_SOCK = 15.5;
    /** Spitzen des Pentagramms; der Kreis liegt bei R_PENT + 0.5. Alles innerhalb {@link #PIT_R} bricht ein. */
    static final double R_PENT = 8.5, PIT_R = 8.5;
    /** Schacht unter dem Trichter. */
    static final double SHAFT_R = 4.5;
    /** Lavaspiegel des Strudels unter der Laufhoehe F. */
    static final int LAVA_DOWN = 27;
    /** Radius des Platzes (Boden aus Schwarzsteinziegeln). */
    static final double PLAZA_RAD = 20.0;

    /** Wie weit ein Punkt vom Rand liegt: 0 = Mitte, 1 = Rand (zerklueftet), groesser = draussen. */
    static double radius(int gx, int gz, int x, int z) {
        double nx = (x - gx) / (double) RX, nz = (z - centerZ(gz)) / (double) RZ;
        double a = Math.atan2(nz, nx);
        double wobble = 1 + 0.045 * Math.sin(a * 4 + 0.7) + 0.035 * Math.cos(a * 7 - 1.1) + 0.025 * Math.sin(a * 13 + 2.4)
                + 0.03 * (hash((int) Math.round(a * 20), 0, 0, 40) - 0.5);
        return Math.sqrt(nx * nx + nz * nz) / wobble;
    }

    // =====================================================================
    // Lage in der Hoehle
    // =====================================================================

    /** Grundgestein-Decke: darueber wird nie etwas veraendert (wie bei den Nether-Orten, y 121). */
    static final int TOP = 121;
    /** Laufhoehe: Spitze bleibt ueber dem Lavasee, Hoerner und Freiraum bleiben unter {@link #TOP}. */
    static final int F_MIN = 68, F_MAX = 103;
    /** Freiraum ueber dem Platz, der geraeumt wird. */
    static final int HEADROOM = 14;
    /** Liegt Boden oder Lava hoechstens so tief unter der Spitze, steht die Insel auf einem Felsstiel (sonst schwebt sie). */
    static final int ANCHOR_MAX = 12;

    /**
     * Insel in der geladenen Welt bauen: Hoehe waehlen, Freiraum schaffen, Insel setzen, bei wenig Platz darunter einen
     * Felsstiel. {@code keepF} &gt; 0: Neubau an Ort und Stelle (gleiche Hoehe).
     */
    static GateBuilder.Built place(World w, int gx, int gz, int keepF) {
        int f = keepF > 0 ? keepF : chooseHeight(w, gx, gz);
        clearAround(w, gx, gz, f);
        build(w, gx, gz, f);
        int tip = f - 1 - DEPTH - 2;
        int below = firstBelow(w, gx, centerZ(gz) + 2, tip);
        if (below != Integer.MIN_VALUE && tip - below <= ANCHOR_MAX) anchor(w, gx, gz, f, below);
        return new GateBuilder.Built(f, gx, f - 1, centerZ(gz));                // Rauch steigt aus der Mitte des Sterns
    }

    /**
     * Laufhoehe, bei der am wenigsten Fels und Lava weg muss (Platz und Freiraum darueber). Leicht bevorzugt: Luft
     * unter der Spitze (die Insel soll schweben) und eine mittlere Hoehe.
     */
    static int chooseHeight(World w, int gx, int gz) {
        int best = (F_MIN + F_MAX) / 2;
        double bestCost = Double.MAX_VALUE;
        for (int f = F_MIN; f <= F_MAX; f += 2) {
            double cost = 0;
            for (int x = gx - RX; x <= gx + RX; x += 3) {
                for (int z = centerZ(gz) - RZ; z <= centerZ(gz) + RZ; z += 3) {
                    double r = radius(gx, gz, x, z);
                    if (r > 1.0) continue;
                    for (int y = f; y <= f + 10; y += 2) {
                        Material m = w.getBlockAt(x, y, z).getType();
                        if (m == Material.LAVA) cost += 3;
                        else if (!m.isAir()) cost += 1;
                    }
                    if (r < 0.4) {
                        for (int y = f - DEPTH - 12; y <= f - DEPTH - 4; y += 2) if (w.getBlockAt(x, y, z).getType().isAir()) cost -= 0.3;
                    }
                }
            }
            cost += Math.abs(f - 78) * 0.4;
            if (cost < bestCost) {
                bestCost = cost;
                best = f;
            }
        }
        return best;
    }

    /**
     * Freiraum ueber Insel und Rand raeumen (nie Grundgestein, nie ueber {@link #TOP}) und angrenzende Lava zu Basalt
     * machen, damit sie nicht auf den Platz laeuft.
     */
    static void clearAround(World w, int gx, int gz, int f) {
        int cz = centerZ(gz);
        for (int x = gx - RX - 10; x <= gx + RX + 10; x++) {
            for (int z = cz - RZ - 10; z <= cz + RZ + 10; z++) {
                double r = radius(gx, gz, x, z);
                if (r > 1.45) continue;
                int top = Math.min(TOP, f + HEADROOM + 3);
                for (int y = f; y <= top; y++) {
                    org.bukkit.block.Block b = w.getBlockAt(x, y, z);
                    Material m = b.getType();
                    if (m == Material.BEDROCK || m.isAir()) continue;
                    boolean inside = r <= 1.3 && y <= f + HEADROOM;
                    if (inside) b.setType(Material.AIR, false);
                    else if (m == Material.LAVA) b.setType(Material.BASALT, false);       // Rand und Decke des Freiraums
                }
            }
        }
    }

    /** Erster Block unter (x, from, z), der nicht Luft ist (auch Lava), oder MIN_VALUE bis hinunter zum Lavasee. */
    static int firstBelow(World w, int x, int z, int from) {
        for (int y = from; y >= 31; y--) if (!w.getBlockAt(x, y, z).getType().isAir()) return y;
        return Integer.MIN_VALUE;
    }

    /** Insel bauen. F = Laufhoehe (oberster Inselblock bei F - 1). */
    static void build(World w, int gx, int gz, int f) {
        int cz = centerZ(gz);

        // ---- Fels: oben Netherrack und Nyzel, darunter eine zerklueftete Spitze
        for (int x = gx - RX - 4; x <= gx + RX + 4; x++) {
            for (int z = cz - RZ - 4; z <= cz + RZ + 4; z++) {
                double r = radius(gx, gz, x, z);
                if (r > 1.0) continue;
                for (int y = f; y <= f + 14; y++) if (!w.getBlockAt(x, y, z).getType().isAir()) set(w, x, y, z, Material.AIR);
                set(w, x, f - 1, z, surface(x, z, r));
                // Spitze: tief in der Mitte, mit Rippen und Zacken nach unten
                double rib = 0.5 + 0.5 * Math.sin(Math.atan2(z - cz, x - gx) * 6 + hash(x, 0, z, 41));
                int depth = (int) Math.round((1 - Math.pow(r, 1.3)) * DEPTH * (0.8 + 0.35 * rib) + (hash(x, 0, z, 42) - 0.5) * 4);
                depth = Math.max(1, depth);
                int bottom = f - 1 - depth;
                for (int y = f - 2; y >= bottom; y--) set(w, x, y, z, y >= f - 3 ? Material.NETHERRACK : rock(x, y, z, f - y));
                // Unterseite: Trauerranken, Basaltzapfen
                double h = hash(x, 1, z, 43);
                if (h < 0.10) {
                    int len = 1 + (int) (hash(x, 2, z, 44) * 4);
                    for (int k = 1; k <= len; k++) hang(w, x, bottom - k, z, k == len ? "minecraft:weeping_vines" : "minecraft:weeping_vines_plant");
                } else if (h < 0.15 && depth >= 6) {
                    int len = 1 + (int) (hash(x, 3, z, 45) * 3);
                    for (int k = 1; k <= len; k++) setData(w, x, bottom - k, z, data("minecraft:basalt[axis=y]", Material.BASALT));
                }
                // Bewuchs auf dem Rasen (nicht auf Weg und Platz, die kommen danach)
                double fl = hash(x, 4, z, 46);
                if (r < 0.97 && fl < 0.16) {
                    Material below = w.getBlockAt(x, f - 1, z).getType();
                    String plant;
                    if (below == Material.SOUL_SOIL) plant = fl < 0.015 ? "minecraft:soul_fire" : null;
                    else if (below == Material.CRIMSON_NYLIUM) plant = fl < 0.09 ? "minecraft:crimson_roots" : fl < 0.12 ? "minecraft:crimson_fungus" : null;
                    else plant = fl < 0.012 ? "minecraft:fire" : null;
                    if (plant != null) hang(w, x, f, z, plant);
                }
            }
        }
        rimRocks(w, gx, gz, f);

        // ---- SH26: runder Platz, darunter Schacht und Lavastrudel, oben Pentagramm, Pfade und Sockelkreise
        int pcz = centerZ(gz);
        for (int x = gx - (int) PLAZA_RAD - 1; x <= gx + (int) PLAZA_RAD + 1; x++) {
            for (int z = pcz - (int) PLAZA_RAD - 1; z <= pcz + (int) PLAZA_RAD + 1; z++) {
                double r = Math.hypot(x - gx, z - pcz);
                if (r > PLAZA_RAD || radius(gx, gz, x, z) > 0.95) continue;
                set(w, x, f - 1, z, plaza(x, z));
                for (int y = f; y <= f + 2; y++) set(w, x, y, z, Material.AIR);
            }
        }
        pit(w, gx, gz, f);
        sealPit(w, gx, gz, f);

        // ---- Weg vom Suedrand bis zum Platz (3 breit)
        int south = pcz;
        while (radius(gx, gz, gx, south + 1) <= 1.0) south++;
        for (int z = pcz + (int) PLAZA_RAD; z <= south; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(w, gx + dx, f - 1, z, path(gx + dx, z, dx, gz));
                set(w, gx + dx, f, z, Material.AIR);
            }
        }

        pedestals(w, gx, gz, f);

        // ---- Seelenlaternen an Pfosten am Weg, zwei Lavafaelle an den Flanken
        for (int z : new int[]{south - 2, south - 6}) {
            for (int side = -1; side <= 1; side += 2) {
                if (radius(gx, gz, gx + side * 3, z) > 0.93) continue;
                set(w, gx + side * 3, f, z, Material.POLISHED_BLACKSTONE_BRICK_WALL);
                set(w, gx + side * 3, f + 1, z, Material.POLISHED_BLACKSTONE_BRICK_WALL);
                hang(w, gx + side * 3, f + 2, z, "minecraft:soul_lantern[hanging=false]");
            }
        }
        for (int side = -1; side <= 1; side += 2) lavafall(w, gx, gz, f, side);
    }

    // =====================================================================
    // Baustoffe
    // =====================================================================

    /** Podeste mit Sockelblock, Namensschild und Feuerschalen (auch zum Nachruesten). */
    static void pedestals(World w, int gx, int gz, int f) {
        GateBuilder.Layout l = GateBuilder.layout(DimensionKind.HELL);
        for (int i = 0; i < l.pedestals().length; i++) {
            int[] p = l.pedestals()[i];
            int px = gx + p[0], pz = gz + p[2];
            if (i == GateBuilder.MINI_BOSS_SLOT) behemothPodium(w, px, f, pz);
            else devilPodium(w, px, f, pz);
            set(w, px, f + p[1], pz, GateBuilder.pedestal(DimensionKind.HELL, false));
            // TP7 (0.74): kein Namensschild mehr, der Name steht im Sockel
            for (int[] b : GateBuilder.bowls(DimensionKind.HELL, i)) bowl(w, gx + b[0], f + b[1], gz + b[2], true);
        }
    }

    /** Glattes Rauschen ohne Welt (fuer Flecken auf der Oberflaeche). */
    private static double smooth(int x, int z, int salt) {
        return 0.5 + 0.25 * Math.sin(x * 0.21 + salt) * Math.cos(z * 0.17 - salt * 0.5) + 0.25 * Math.sin((x + z) * 0.11 + salt * 1.7);
    }

    private static Material surface(int x, int z, double r) {
        if (r > 0.94) return hash(x, 0, z, 47) < 0.5 ? Material.BLACKSTONE : Material.NETHERRACK;
        double s = smooth(x, z, 3);
        if (s > 0.68) return Material.CRIMSON_NYLIUM;
        if (s < 0.30) return Material.SOUL_SOIL;
        double h = hash(x, 0, z, 48);
        return h < 0.08 ? Material.NETHER_WART_BLOCK : h < 0.14 ? Material.BLACKSTONE : Material.NETHERRACK;
    }

    /** Fels der Spitze: Schwarzstein, Basalt, Netherrack, tiefer mehr Magma; selten vergoldet oder Golderz. */
    private static Material rock(int x, int y, int z, int below) {
        double h = hash(x, y, z, 49);
        if (below > 6 && h < 0.035) return Material.MAGMA_BLOCK;
        if (h < 0.055) return Material.NETHER_GOLD_ORE;
        if (h < 0.07) return Material.GILDED_BLACKSTONE;
        if (h < 0.45) return Material.BLACKSTONE;
        if (h < 0.70) return Material.BASALT;
        if (h < 0.80) return Material.SMOOTH_BASALT;
        return Material.NETHERRACK;
    }

    private static Material path(int x, int z, int dx, int gz) {
        if (dx == 0) return Math.floorMod(z - gz, 4) == 0 ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS;
        double h = hash(x, 0, z, 50);
        return h < 0.30 ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS : h < 0.45 ? Material.BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS;
    }

    /** Platz: Schwarzsteinziegel, teils rissig, vereinzelt Glut. */
    private static Material plaza(int x, int z) {
        double h = hash(x, 3, z, 52);
        return h < 0.22 ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS : h < 0.28 ? Material.POLISHED_BLACKSTONE : h < 0.285 ? Material.MAGMA_BLOCK
                : Material.POLISHED_BLACKSTONE_BRICKS;
    }

    // =====================================================================
    // SH26: Schlund, Pentagramm, Pfade, Sockelkreise
    // =====================================================================

    private static double segDist(double px, double pz, double x0, double z0, double x1, double z1) {
        double vx = x1 - x0, vz = z1 - z0;
        double t = Math.max(0, Math.min(1, ((px - x0) * vx + (pz - z0) * vz) / (vx * vx + vz * vz)));
        return Math.hypot(px - x0 - t * vx, pz - z0 - t * vz);
    }

    /**
     * Alle Zellen (x, z, Abstand zur Mitte) der roten Linien: Kreis um das umgedrehte Pentagramm (Spitze nach Sueden),
     * das Pentagramm selbst, je ein Pfad zu den 7 Sockeln und ein Kreis um jeden Sockel. Gerastert ueber den Abstand
     * zur Ideallinie, damit alles spiegelgleich zur Nord-Sued-Achse ist.
     */
    static List<double[]> lineCells(int gx, int gz) {
        int cz = centerZ(gz);
        List<double[]> segs = new ArrayList<>();
        List<double[]> rings = new ArrayList<>();
        rings.add(new double[]{gx, cz, R_PENT + 0.5});
        double[][] pp = new double[5][];
        for (int k = 0; k < 5; k++) {
            double t = 2 * Math.PI * k / 5 + Math.PI / 2;
            pp[k] = new double[]{gx + Math.cos(t) * R_PENT, cz + Math.sin(t) * R_PENT};
        }
        for (int k = 0; k < 5; k++) segs.add(new double[]{pp[k][0], pp[k][1], pp[(k + 2) % 5][0], pp[(k + 2) % 5][1]});
        int[][] peds = GateBuilder.layout(DimensionKind.HELL).pedestals();
        for (int i = 0; i < peds.length; i++) {
            double px = gx + peds[i][0], pz = gz + peds[i][2];
            double ring = i == GateBuilder.MINI_BOSS_SLOT ? 3.5 : 2.5;
            double d = Math.hypot(px - gx, pz - cz), ux = (px - gx) / d, uz = (pz - cz) / d;
            segs.add(new double[]{gx + ux * (R_PENT + 1), cz + uz * (R_PENT + 1), gx + ux * (d - ring), cz + uz * (d - ring)});
            rings.add(new double[]{px, pz, ring});
        }
        List<double[]> out = new ArrayList<>();
        int reach = (int) (R_SOCK + 4);
        for (int x = gx - reach; x <= gx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                boolean on = false;
                for (double[] sg : segs) if (segDist(x, z, sg[0], sg[1], sg[2], sg[3]) < 0.5) { on = true; break; }
                if (!on) for (double[] rg : rings) if (Math.abs(Math.hypot(x - rg[0], z - rg[1]) - rg[2]) < 0.5) { on = true; break; }
                if (on) out.add(new double[]{x, z, Math.hypot(x - gx, z - cz)});
            }
        }
        return out;
    }

    /** Zellen (x, z) des Deckels, der beim Oeffnen einbricht: alles innerhalb des Kreises. */
    static List<int[]> pitCells(int gx, int gz) {
        int cz = centerZ(gz);
        List<int[]> out = new ArrayList<>();
        int r = (int) Math.ceil(PIT_R);
        for (int x = gx - r; x <= gx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            if (Math.hypot(x - gx, z - cz) < PIT_R) out.add(new int[]{x, z});
        }
        return out;
    }

    /** Liegt (x, z) im Schlund (Kreisflaeche)? */
    static boolean inPit(int gx, int gz, double x, double z) {
        return Math.hypot(x - (gx + 0.5), z - (centerZ(gz) + 0.5)) < PIT_R;
    }

    /** Geschuetzte Bloecke: Deckel und Kreis (zwei Lagen), damit sich niemand vor dem Ritual hineingraebt. */
    static List<int[]> protectedFloor(int gx, int gz, int f) {
        int cz = centerZ(gz);
        List<int[]> out = new ArrayList<>();
        int r = (int) Math.ceil(PIT_R + 1);
        for (int x = gx - r; x <= gx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            if (Math.hypot(x - gx, z - cz) >= PIT_R + 1) continue;
            out.add(new int[]{x, f - 1, z});
            out.add(new int[]{x, f - 2, z});
        }
        return out;
    }

    /** Deckel schliessen: Boden innerhalb des Kreises und alle Linien (rot). */
    static void sealPit(World w, int gx, int gz, int f) {
        for (int[] c : pitCells(gx, gz)) {
            set(w, c[0], f - 1, c[1], plaza(c[0], c[1]));
            set(w, c[0], f - 2, c[1], Material.BLACKSTONE);
        }
        for (double[] c : lineCells(gx, gz)) set(w, (int) c[0], f - 1, (int) c[1], Material.RED_NETHER_BRICKS);
    }

    /** Deckel sofort offen (Neubau eines offenen Tors). */
    static void openPit(World w, int gx, int gz, int f) {
        for (int[] c : pitCells(gx, gz)) {
            set(w, c[0], f - 1, c[1], Material.AIR);
            set(w, c[0], f - 2, c[1], Material.AIR);
        }
    }

    /** Linien ab Abstand {@code minR} (zur Mitte) in {@code m} faerben; eingebrochene (Luft) bleiben, wie sie sind. */
    static void paintLines(World w, int gx, int gz, int f, Material m, double minR) {
        for (double[] c : lineCells(gx, gz)) {
            if (c[2] < minR) continue;
            Block b = w.getBlockAt((int) c[0], f - 1, (int) c[1]);
            if (!b.getType().isAir() && b.getType() != m) b.setType(m, false);
        }
    }

    /**
     * Schlund unter dem Deckel: fester Kern aus Fels, darin ein Trichter (von Radius 8 auf 4,5), der Schacht und ganz
     * unten ein breiterer Kessel mit Lavastrudel (drei Magma-Spiralarme). Zwei Lavafaelle laufen die Schachtwand hinab.
     */
    static void pit(World w, int gx, int gz, int f) {
        int cz = centerZ(gz);
        int lava = f - LAVA_DOWN;
        // Kern: damit Schacht und Kessel ueberall Waende haben (auch wo die Felsspitze duenn ist)
        for (int y = lava - 4; y <= f - 3; y++) {
            double rad = 11.5 - Math.max(0, (lava - 1 - y)) * 2.5;          // bis unter den Kesselboden voll, dann spitz
            for (int x = gx - 12; x <= gx + 12; x++) for (int z = cz - 12; z <= cz + 12; z++) {
                double d = Math.hypot(x - gx, z - cz) + (hash(x, y, z, 70) - 0.5) * 1.2;
                if (d > rad) continue;
                Material m = w.getBlockAt(x, y, z).getType();
                if (m.isAir() || m == Material.LAVA) set(w, x, y, z, rock(x, y, z, f - y));
            }
        }
        // Trichter und Schacht
        for (int y = f - 3; y > lava + 7; y--) {
            int d = f - 1 - y;
            double rad = Math.max(SHAFT_R, PIT_R - 0.05 - (d - 1) * 0.55);
            for (int x = gx - 9; x <= gx + 9; x++) for (int z = cz - 9; z <= cz + 9; z++) {
                if (Math.hypot(x - gx, z - cz) < rad + (hash(x, y, z, 71) - 0.5) * 0.6) set(w, x, y, z, Material.AIR);
            }
        }
        // Kessel: unten breit, nach oben zum Schacht hin enger; Boden Basalt, Lava mit Spiralarmen
        for (int x = gx - 10; x <= gx + 10; x++) {
            for (int z = cz - 10; z <= cz + 10; z++) {
                double r = Math.hypot(x - gx, z - cz);
                double rc = 7.5 + hash(x, 0, z, 72) * 0.8;
                for (int y = lava + 1; y <= lava + 7; y++) {
                    if (r <= Math.max(SHAFT_R, rc - (y - lava - 1) * 0.5)) set(w, x, y, z, Material.AIR);
                }
                if (r <= rc) {
                    set(w, x, lava - 1, z, Material.BASALT);
                    double ang = Math.atan2(z - cz, x - gx);
                    double arm = ((ang * 3 / (2 * Math.PI)) * 2 + r * 0.28) % 1.0;
                    if (arm < 0) arm += 1;
                    set(w, x, lava, z, r < 1.2 || arm < 0.22 ? Material.MAGMA_BLOCK : Material.LAVA);
                }
            }
        }
        // Lavafaelle: Quelle in einer Kerbe der Schachtwand knapp unter dem Trichter
        int fallY = f - 11;
        for (double t : new double[]{0.6, 3.6}) {
            int x = gx + (int) Math.round(Math.cos(t) * (SHAFT_R + 1)), z = cz + (int) Math.round(Math.sin(t) * (SHAFT_R + 1));
            set(w, x, fallY, z, Material.LAVA);
        }
    }

    // =====================================================================
    // Teile
    // =====================================================================

    /** Ein paar Felsbrocken und abgebrochene Zacken am Rand (nicht auf Platz und Weg). */
    private static void rimRocks(World w, int gx, int gz, int f) {
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * Math.PI * 2 + hash(i, 0, 0, 53) * 0.3;
            int x = gx + (int) Math.round(Math.cos(a) * RX * 0.86), z = centerZ(gz) + (int) Math.round(Math.sin(a) * RZ * 0.86);
            if (Math.abs(x - gx) <= 3 && z > centerZ(gz)) continue;                // Weg
            if (radius(gx, gz, x, z) > 0.97) continue;
            int hgt = 1 + (int) (hash(x, 0, z, 54) * 4);
            for (int dy = 0; dy < hgt; dy++) set(w, x, f + dy, z, dy == hgt - 1 ? Material.BLACKSTONE_WALL : Material.BLACKSTONE);
            if (hash(x, 1, z, 55) < 0.5) set(w, x + 1, f, z, Material.BLACKSTONE);
        }
    }

    /** Podest eines Teufels, 3 hoch: Sockel 3 × 3, Stufenring aus roten Netherziegeln, Basaltsaeule, oben der Sockelblock. */
    private static void devilPodium(World w, int px, int f, int pz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            set(w, px + dx, f - 1, pz + dz, Material.POLISHED_BLACKSTONE_BRICKS);
            set(w, px + dx, f, pz + dz, dx != 0 && dz != 0 ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
            if (dx != 0 || dz != 0) for (int dy = 2; dy <= 4; dy++) if (free(w, px + dx, f + dy, pz + dz)) set(w, px + dx, f + dy, pz + dz, Material.AIR);
        }
        GateBuilder.stairRing(w, px, f + 1, pz, "red_nether_brick");
        setData(w, px, f + 1, pz, data("minecraft:polished_basalt[axis=y]", Material.BASALT));
    }

    /** Behemoths Podest, 4 hoch: runde Stufe 5 × 5, Ring aus Schwarzsteinstufen um weinenden Obsidian, Basaltsaeule. */
    private static void behemothPodium(World w, int px, int f, int pz) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz > 5) continue;
            boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
            set(w, px + dx, f - 1, pz + dz, Material.POLISHED_BLACKSTONE_BRICKS);
            set(w, px + dx, f, pz + dz, edge && (dx == 0 || dz == 0) ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
            for (int dy = 2; dy <= 5; dy++) if (free(w, px + dx, f + dy, pz + dz)) set(w, px + dx, f + dy, pz + dz, Material.AIR);
            if (edge) {
                String face = Math.abs(dx) == 2 ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                hang(w, px + dx, f + 1, pz + dz, "minecraft:polished_blackstone_brick_stairs[facing=" + face + ",half=bottom]");
            } else {
                set(w, px + dx, f + 1, pz + dz, Material.CRYING_OBSIDIAN);
            }
        }
        GateBuilder.stairRing(w, px, f + 2, pz, "red_nether_brick");
        setData(w, px, f + 1, pz, data("minecraft:polished_basalt[axis=y]", Material.BASALT));
        setData(w, px, f + 2, pz, data("minecraft:polished_basalt[axis=y]", Material.BASALT));
    }

    /** Schild mit dem Namen des Teufels (Karmesinholz, rote leuchtende Schrift), unten am Podest zur Mitte. */
    private static void nameSign(World w, int gx, int gz, int f, int slot) {
        int[] at = GateBuilder.signAt(DimensionKind.HELL, gx, gz, f, slot);
        org.bukkit.block.BlockFace face = GateBuilder.innerFace(DimensionKind.HELL, slot);
        Block b = w.getBlockAt(at[0], at[1], at[2]);
        if (!b.getType().isAir() && !b.getType().name().contains("SIGN")) return;
        setData(w, at[0], at[1], at[2], data("minecraft:crimson_wall_sign[facing=" + face.name().toLowerCase(java.util.Locale.ROOT) + "]", Material.AIR));
        if (!(b.getState() instanceof org.bukkit.block.Sign sign)) return;
        int v = slot == GateBuilder.MINI_BOSS_SLOT ? de.patrick.forgottenruins.statue.Figures.MINI_BOSS : slot;
        String name = de.patrick.forgottenruins.statue.Figures.name(de.patrick.forgottenruins.statue.StatueKind.TEUFEL, v);
        org.bukkit.block.sign.SignSide side = sign.getSide(org.bukkit.block.sign.Side.FRONT);
        side.line(0, net.kyori.adventure.text.Component.empty());
        side.line(1, net.kyori.adventure.text.Component.text(name));
        side.line(2, net.kyori.adventure.text.Component.empty());
        side.line(3, net.kyori.adventure.text.Component.empty());
        side.setColor(org.bukkit.DyeColor.RED);
        side.setGlowingText(true);
        sign.setWaxed(true);
        sign.update(true, false);
    }

    /** Feuerschale: Kessel auf einem Fuss aus gemeisseltem Schwarzstein (brennend mit Lava gefuellt, wie im Himmel). */
    private static void bowl(World w, int x, int y, int z, boolean withFoot) {
        if (withFoot) {
            set(w, x, y - 1, z, Material.POLISHED_BLACKSTONE_BRICKS);
            set(w, x, y, z, Material.CHISELED_POLISHED_BLACKSTONE);
        }
        set(w, x, y + 1, z, Material.CAULDRON);
    }

    /** Lavafall an einer Flanke: Quelle in einer Kerbe im Rand, die Lava laeuft ueber die Kante nach unten. */
    private static void lavafall(World w, int gx, int gz, int f, int side) {
        int z = centerZ(gz) - 4;
        int x = gx + side * RX;
        while (radius(gx, gz, x, z) > 0.98) x -= side;                       // aeussere Inselspalte
        for (int k = 0; k <= 2; k++) {
            int cx = x - side * k;
            set(w, cx, f - 1, z, k == 0 ? Material.LAVA : Material.MAGMA_BLOCK);
            set(w, cx, f - 1, z - 1, Material.BLACKSTONE);
            set(w, cx, f - 1, z + 1, Material.BLACKSTONE);
            set(w, cx, f, z - 1, Material.BLACKSTONE_WALL);
            set(w, cx, f, z + 1, Material.BLACKSTONE_WALL);
        }
        // in der Welt fliesst die Lava von selbst herab; in der Vorschau angedeutet bis zur Unterkante
        Block b = w.getBlockAt(x + side, f - 1, z);
        if (b.getType().isAir()) set(w, x + side, f - 1, z, Material.LAVA);
    }

    // =====================================================================
    // Felsstiel (wenn die Hoehle zu klein ist)
    // =====================================================================

    /**
     * Felsstiel von der Inselspitze hinunter bis {@code groundY}: unten breit wie ein Kegel, oben schmal, leicht
     * verdreht, aus Basalt und Schwarzstein. So steht die Insel, wo die Hoehle nicht hoch genug zum Schweben ist.
     */
    static void anchor(World w, int gx, int gz, int f, int groundY) {
        int cx = gx, cz = centerZ(gz) + 2;
        int top = f - DEPTH + 2;
        for (int y = groundY; y <= top; y++) {
            double t = (y - groundY) / (double) Math.max(1, top - groundY);       // 0 unten, 1 oben
            double rad = 3.2 + 6.5 * Math.pow(1 - t, 2.2);
            double ox = Math.sin(t * 3.1) * 2.0, oz = Math.cos(t * 2.3) * 1.5;
            for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) {
                double d = Math.hypot(dx - ox, dz - oz) + (hash(cx + dx, y, cz + dz, 60) - 0.5) * 1.4;
                if (d > rad) continue;
                Material m = hash(cx + dx, y, cz + dz, 61) < 0.55 ? Material.BASALT : hash(cx + dx, y, cz + dz, 62) < 0.92 ? Material.BLACKSTONE : Material.MAGMA_BLOCK;
                BlockData bd = m == Material.BASALT ? data("minecraft:basalt[axis=y]", Material.BASALT) : m.createBlockData();
                setData(w, cx + dx, y, cz + dz, bd);
            }
        }
    }
}
