package de.patrick.forgottenruins.boss;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 0.63.1: Ein echter Blitz als Strahl (Heilige Blitze des Loewen). Zickzack-Linie aus duennen, leuchtenden
 * Block-Displays mit blauweissem Schein und ein paar Verzweigungen; die Form springt alle paar Ticks neu, wie ein
 * zuckender Blitz. Die Displays werden wiederverwendet (kein Spawnen je Tick).
 */
final class LightningBeam {

    private static final BlockData CORE = Material.WHITE_CONCRETE.createBlockData();
    private static final Color GLOW = Color.fromRGB(150, 190, 255);
    private static final int POOL = 40;

    private final List<BlockDisplay> pool = new ArrayList<>();
    private final World world;
    private Location origin;

    LightningBeam(World world) {
        this.world = world;
    }

    /** Neuen Blitz von {@code from} in Richtung {@code dir} ueber {@code length} Bloecke zeichnen. */
    void draw(Location from, Vector dir, double length, float thickness) {
        if (length < 0.5) {
            hideAll();
            return;
        }
        Location o = from.clone();
        o.setYaw(0);
        o.setPitch(0);
        if (this.pool.isEmpty()) {
            for (int i = 0; i < POOL; i++) {
                this.pool.add(this.world.spawn(o, BlockDisplay.class, d -> {
                    d.setPersistent(false);
                    d.setBlock(CORE);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setGlowing(true);
                    d.setGlowColorOverride(GLOW);
                    d.setViewRange(3f);
                    d.setTeleportDuration(0);
                    d.setTransformationMatrix(new Matrix4f().scale(0.0001f));
                }));
            }
        } else if (this.origin == null || this.origin.distanceSquared(o) > 1.0E-4) {
            for (BlockDisplay d : this.pool) d.teleport(o);
        }
        this.origin = o;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector3f d = new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ()).normalize();
        Vector3f side = new Vector3f(d).cross(0, 1, 0);
        if (side.lengthSquared() < 1.0E-4) side.set(1, 0, 0);
        side.normalize();
        Vector3f up = new Vector3f(side).cross(d).normalize();
        int used = 0;
        // Hauptast: Zickzack, Ausschlag waechst etwas mit der Entfernung
        List<Vector3f> pts = new ArrayList<>();
        pts.add(new Vector3f());
        double t = 0;
        while (t < length) {
            t = Math.min(length, t + 0.8 + r.nextDouble() * 1.1);
            float amp = (float) (0.25 + 0.45 * t / length);
            Vector3f p = new Vector3f(d).mul((float) t)
                    .add(new Vector3f(side).mul((float) ((r.nextDouble() * 2 - 1) * amp)))
                    .add(new Vector3f(up).mul((float) ((r.nextDouble() * 2 - 1) * amp * 0.7)));
            if (t >= length) p = new Vector3f(d).mul((float) length);
            pts.add(p);
        }
        for (int i = 1; i < pts.size() && used < POOL; i++) {
            segment(this.pool.get(used++), pts.get(i - 1), pts.get(i), thickness);
        }
        // Verzweigungen: 2–3 kurze Aeste vom Hauptast weg
        int branches = 2 + r.nextInt(2);
        for (int b = 0; b < branches && pts.size() > 3; b++) {
            Vector3f at = new Vector3f(pts.get(1 + r.nextInt(pts.size() - 2)));
            Vector3f bd = new Vector3f(d).add(new Vector3f(side).mul((float) (r.nextBoolean() ? 1.2 : -1.2)))
                    .add(new Vector3f(up).mul((float) (r.nextDouble() - 0.5))).normalize();
            for (int k = 0; k < 3 && used < POOL; k++) {
                Vector3f next = new Vector3f(at).add(new Vector3f(bd).mul((float) (0.5 + r.nextDouble() * 0.6)))
                        .add(new Vector3f(side).mul((float) ((r.nextDouble() - 0.5) * 0.4)));
                segment(this.pool.get(used++), at, next, thickness * 0.6f);
                at = next;
            }
        }
        for (int i = used; i < this.pool.size(); i++) this.pool.get(i).setTransformationMatrix(new Matrix4f().scale(0.0001f));
    }

    private static void segment(BlockDisplay disp, Vector3f a, Vector3f b, float th) {
        Vector3f v = new Vector3f(b).sub(a);
        float len = v.length();
        if (len < 1.0E-3) {
            disp.setTransformationMatrix(new Matrix4f().scale(0.0001f));
            return;
        }
        Quaternionf q = new Quaternionf().rotationTo(0, 0, 1, v.x / len, v.y / len, v.z / len);
        disp.setInterpolationDuration(0);
        disp.setTransformationMatrix(new Matrix4f().translate(a).rotate(q).translate(-th / 2, -th / 2, 0).scale(th, th, len + th * 0.5f));
    }

    void hideAll() {
        for (BlockDisplay d : this.pool) d.setTransformationMatrix(new Matrix4f().scale(0.0001f));
    }

    void remove() {
        for (BlockDisplay d : this.pool) d.remove();
        this.pool.clear();
        this.origin = null;
    }
}
