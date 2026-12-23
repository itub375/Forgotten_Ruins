package de.patrick.forgottenruins.site;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Wie ein Bauplan in der Welt liegt: Ecke der Struktur (kleinste Koordinaten) und Drehung in 90-Grad-Schritten.
 * Gespiegelt wird bei Jigsaw-Strukturen nicht.
 */
public record Placement(int ox, int oy, int oz, int rot, int sizeX, int sizeZ, int sizeY, boolean flip) {

    /** Aufrecht (wie bisher). */
    public Placement(int ox, int oy, int oz, int rot, int sizeX, int sizeZ) {
        this(ox, oy, oz, rot, sizeX, sizeZ, 0, false);
    }

    /**
     * 0.41 (NE8): Welt-y einer Bauplan-Hoehe. Kopfueber ({@link #flip}) liegt Bauplan-y 0 ganz oben: Die Kirche haengt an
     * der Decke, {@link #oy} ist auch dann die kleinste Welt-y.
     */
    public int y(int ly) {
        return this.flip ? this.oy + this.sizeY - 1 - ly : this.oy + ly;
    }

    /** Bauplan-x/z um rot*90 Grad drehen (k=1: (x,z) -> (-z,x)). */
    private static int[] turn(int x, int z, int rot) {
        return switch (Math.floorMod(rot, 4)) {
            case 1 -> new int[] {-z, x};
            case 2 -> new int[] {-x, -z};
            case 3 -> new int[] {z, -x};
            default -> new int[] {x, z};
        };
    }

    private int[] minCorner() {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (int[] c : new int[][] {{0, 0}, {this.sizeX - 1, 0}, {0, this.sizeZ - 1}, {this.sizeX - 1, this.sizeZ - 1}}) {
            int[] t = turn(c[0], c[1], this.rot);
            minX = Math.min(minX, t[0]);
            minZ = Math.min(minZ, t[1]);
        }
        return new int[] {minX, minZ};
    }

    public Block block(World w, Layout.Vec v) {
        int[] t = turn(v.x(), v.z(), this.rot);
        int[] m = minCorner();
        return w.getBlockAt(this.ox + t[0] - m[0], y(v.y()), this.oz + t[1] - m[1]);
    }

    /** 0.32: Bauplan-x/z -> Welt-x/z (wie {@link #block}, ohne Welt). */
    public int[] world(int x, int z) {
        int[] t = turn(x, z, this.rot);
        int[] m = minCorner();
        return new int[] {this.ox + t[0] - m[0], this.oz + t[1] - m[1]};
    }

    /** Umkehrung von {@link #block}: Weltkoordinaten (x, z) -> Bauplan (x, z). */
    public int[] local(int wx, int wz) {
        int[] m = minCorner();
        return turn(wx - this.ox + m[0], wz - this.oz + m[1], -this.rot);
    }

    /**
     * Wohin der Ursprung (0, 0, 0) des Bauplans gehoert, damit er gedreht genau diesen Bereich fuellt
     * (fuer Structure.place, das um den Ursprung dreht).
     */
    public Location templateOrigin(World w) {
        int[] m = minCorner();
        return new Location(w, this.ox - m[0], this.oy, this.oz - m[1]);
    }

    /** Drehung als Minecraft-Strukturdrehung (rot 1 = 90 Grad im Uhrzeigersinn, wie (x, z) -> (-z, x)). */
    public org.bukkit.block.structure.StructureRotation rotation() {
        return switch (Math.floorMod(this.rot, 4)) {
            case 1 -> org.bukkit.block.structure.StructureRotation.CLOCKWISE_90;
            case 2 -> org.bukkit.block.structure.StructureRotation.CLOCKWISE_180;
            case 3 -> org.bukkit.block.structure.StructureRotation.COUNTERCLOCKWISE_90;
            default -> org.bukkit.block.structure.StructureRotation.NONE;
        };
    }

    /** Blickrichtung (Bauplan) -> Gierwinkel in der Welt. */
    public float yaw(int fx, int fz) {
        int[] t = turn(fx, fz, this.rot);
        return (float) Math.toDegrees(Math.atan2(-t[0], t[1]));
    }

    /** Richtung (Bauplan) -> Weltrichtung. */
    public int[] direction(int fx, int fz) {
        return turn(fx, fz, this.rot);
    }

    /**
     * Standplatz einer Statue: Mitte ueber dem Sockelblock. 0.41: kopfueber die Unterseite des Sockelblocks (dort haengt
     * die Statue mit den Fuessen; wie tief der Koerper reicht, regelt die Statue).
     */
    public Location stand(World w, Layout.Socket s) {
        Block b = block(w, s.block());
        return new Location(w, b.getX() + 0.5, b.getY() + (this.flip ? 0.0 : 1.0), b.getZ() + 0.5, yaw(s.fx(), s.fz()), 0f);
    }

    /** Groesse der Struktur in der Welt (bei 90/270 Grad vertauscht). */
    public int worldSizeX() {
        return (this.rot & 1) == 0 ? this.sizeX : this.sizeZ;
    }

    public int worldSizeZ() {
        return (this.rot & 1) == 0 ? this.sizeZ : this.sizeX;
    }

    /** 0.36: Grundflaeche (x0, z0, x1, z1) in Weltkoordinaten. */
    public int[] rect() {
        return new int[] {this.ox, this.oz, this.ox + worldSizeX() - 1, this.oz + worldSizeZ() - 1};
    }

    /**
     * Friedhof an der Westseite der Kirche (Bauplan), {@link SiteManager#ANNEX_GAP} Abstand, mittig, gleich gedreht, auf
     * derselben Bodenhoehe ({@code floor} = Block, auf dem man in der Kirche steht).
     */
    public static Placement annex(Placement church, Layout cl, Layout gl, int floor) {
        int ax = -gl.sizeX - SiteManager.ANNEX_GAP, az = (cl.sizeZ - gl.sizeZ) / 2;
        int[] a = church.world(ax, az), b = church.world(ax + gl.sizeX - 1, az + gl.sizeZ - 1);
        int gFloor = gl.intIn("terrain", "floor_y", 2) - 1;
        return new Placement(Math.min(a[0], b[0]), floor - gFloor, Math.min(a[1], b[1]), church.rot(), gl.sizeX, gl.sizeZ);
    }
}
