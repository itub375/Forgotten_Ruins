package de.patrick.forgottenruins.gate;

import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Die leuchtende Flaeche in einer Portaloeffnung, aus Block-Displays zusammengesetzt (nicht gespeichert, wird bei
 * Bedarf neu erzeugt).
 * <ul>
 *   <li>Himmel: hellblauer Himmel in Form des Spitzbogens, davor ziehen drei Wolken langsam von links nach rechts.</li>
 *   <li>Hoelle (Rueckkehrportal): animierter Lavastrudel in Form des Rundbogens (Item-Modell
 *       {@code portal/hoellenbogen}, Textur aus {@code tools/gen_hoellenportal.py}).</li>
 *   <li>Schlund am Hoellentor ({@link #pit}): runde, waagrechte Scheibe mit demselben Strudel
 *       ({@code portal/hoellenschlund}), 4 Bloecke unter dem Platz, wo der Sprung in die Hoelle ausloest.</li>
 * </ul>
 */
final class PortalSurface {

    enum Mode { OFF, FLICKER, ON }

    private final DimensionKind kind;
    private final World world;
    private final int cx, base, plane, toward;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final List<Material> partMaterial = new ArrayList<>();
    private final List<BlockDisplay> clouds = new ArrayList<>();
    /** Hoelle: der Lavastrudel (ein einziges Item-Display). */
    private ItemDisplay swirl;
    /** true = Scheibe im Schlund statt Rundbogen. */
    private final boolean pit;
    private final float[] cloudX;
    private Mode mode = Mode.OFF;
    private int age;

    /** Wolken: Breite und Hoehe (Bloecke). */
    private static final float CLOUD_W = 1.6f, CLOUD_H = 0.55f;

    PortalSurface(DimensionKind kind, World world, int cx, int base, int plane, int toward) {
        this.kind = kind;
        this.world = world;
        this.cx = cx;
        this.base = base;
        this.plane = plane;
        this.toward = toward;
        this.cloudX = new float[]{-2.3f, -0.6f, 0.9f};
        this.pit = false;
    }

    /** Hoellentor: Strudelscheibe im offenen Schlund. {@code y} = Hoehe der Scheibe, (gx, cz) = Mitte. */
    private PortalSurface(World world, int gx, int y, int cz) {
        this.kind = DimensionKind.HELL;
        this.world = world;
        this.cx = gx;
        this.base = y;
        this.plane = cz;
        this.toward = 0;
        this.cloudX = new float[0];
        this.pit = true;
    }

    static PortalSurface pit(World world, int gx, int y, int cz) {
        return new PortalSurface(world, gx, y, cz);
    }

    /** Radius der Schlund-Scheibe; etwas groesser als der Trichter auf dieser Hoehe, damit der Rand in der Wand steckt. */
    static final float PIT_SWIRL_R = 7.7f;

    static final Key MODEL_BOGEN = Key.key("forgotten_ruins", "portal/hoellenbogen");
    static final Key MODEL_SCHLUND = Key.key("forgotten_ruins", "portal/hoellenschlund");
    /** 0.96: Himmelstor (Treppe hinauf ins Licht) und Rueckkehrportal im Himmel (Treppe hinab), Pixel-Art, 11 x 11. */
    static final Key MODEL_HIMMELSTOR = Key.key("forgotten_ruins", "portal/himmelstor");
    static final Key MODEL_HIMMELSABSTIEG = Key.key("forgotten_ruins", "portal/himmelsabstieg");

    boolean matches(World w, int cx, int base, int plane) {
        return this.world.getUID().equals(w.getUID()) && this.cx == cx && this.base == base && this.plane == plane;
    }

    private boolean valid() {
        if (this.kind == DimensionKind.HELL || texturedHeaven()) return this.swirl != null && this.swirl.isValid();
        if (this.parts.isEmpty()) return false;
        for (BlockDisplay d : this.parts) if (!d.isValid()) return false;
        for (BlockDisplay d : this.clouds) if (!d.isValid()) return false;
        return true;
    }

    private void spawn() {
        remove();
        GateBuilder.Layout l = GateBuilder.layout(this.kind);
        // etwas vor der Ebenenmitte zum Betrachter hin, damit nichts in den Rahmen schneidet
        double z = this.plane + 0.5 - 0.04;
        if (texturedHeaven()) {
            spawnSwirl();
        } else if (this.kind == DimensionKind.HEAVEN) {
            for (int dy = 0; dy <= l.openingTop(); dy++) {
                int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
                for (int dx = -3; dx <= 3; dx++) {
                    if (l.inOpening(dx, dy)) {
                        min = Math.min(min, dx);
                        max = Math.max(max, dx);
                    }
                }
                if (min > max) continue;
                add(this.cx + min, this.base + dy, z, max - min + 1, 1f, Material.LIGHT_BLUE_CONCRETE);
            }
            double cz = this.plane + 0.5 + this.toward * 0.07;
            int[] rows = {5, 3, 1};
            for (int i = 0; i < 3; i++) {
                int row = rows[i];
                BlockDisplay c = display(new Location(this.world, this.cx + 0.5, this.base + row + 0.2, cz - 0.01),
                        Material.WHITE_CONCRETE, CLOUD_W, CLOUD_H);
                this.clouds.add(c);
                moveCloud(i, 0);
            }
        } else {
            spawnSwirl();
        }
    }

    /** 0.96: Himmel mit Bild-Textur statt Bloecken und Wolken (`gates.heaven-portal-texture`, Standard an). */
    private boolean texturedHeaven() {
        return this.kind == DimensionKind.HEAVEN
                && de.patrick.forgottenruins.BalanceFile.b("dimensions.heaven-portal-texture", true);
    }

    private ItemStack swirlItem() {
        ItemStack it = new ItemStack(Material.PAPER);
        Key model = this.kind == DimensionKind.HEAVEN
                ? (this.toward < 0 ? MODEL_HIMMELSABSTIEG : MODEL_HIMMELSTOR)
                : this.pit ? MODEL_SCHLUND : MODEL_BOGEN;
        it.setData(DataComponentTypes.ITEM_MODEL, model);
        return it;
    }

    /**
     * Hoelle: ein Item-Display mit dem animierten Strudel. Das Modell ist eine 1 x 1 grosse waagrechte Platte mit der
     * Mitte im Ursprung. Schlund: waagrecht auf Durchmesser skaliert. Rundbogen: aufgestellt (Bildoberkante oben, zum
     * Betrachter gedreht), 9 x 9 Bloecke, von dx -4 bis +4 und von der Schwelle bis 9 Bloecke hoch.
     */
    private void spawnSwirl() {
        Location at;
        Transformation tf;
        if (this.pit) {
            at = new Location(this.world, this.cx + 0.5, this.base + 0.02, this.plane + 0.5);
            float d = PIT_SWIRL_R * 2;
            tf = new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(d, 1f, d), new AxisAngle4f());
        } else {
            // knapp vor der Ebenenmitte zum Betrachter hin; Hoelle 9 x 9, Himmel 11 x 11 Bloecke (Unterkante = Schwelle)
            float size = this.kind == DimensionKind.HEAVEN ? 11f : 9f;
            at = new Location(this.world, this.cx + 0.5, this.base + size / 2, this.plane + 0.5 + this.toward * 0.04);
            org.joml.Quaternionf q = new org.joml.Quaternionf()
                    .rotateY(this.toward >= 0 ? 0f : (float) Math.PI)
                    .rotateX((float) (Math.PI / 2));
            // Item-Displays drehen das Modell intern um 180 Grad um Y; die rechte Drehung hebt das auf, damit die
            // Oberkante des Bildes (Stufe des Bogens) oben bleibt.
            tf = new Transformation(new Vector3f(), q, new Vector3f(size, 1f, size),
                    new org.joml.Quaternionf().rotateY((float) Math.PI));
        }
        Transformation fin = tf;
        this.swirl = this.world.spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(swirlItem());
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setTransformation(fin);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(this.pit ? 2.5f : 1.5f);
            e.setShadowRadius(0f);
        });
    }

    private void add(double x, double y, double z, float w, float h, Material m) {
        BlockDisplay d = display(new Location(this.world, x, y, z), m, w, h);
        this.parts.add(d);
        this.partMaterial.add(m);
    }

    private BlockDisplay display(Location at, Material m, float w, float h) {
        return this.world.spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(m.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                    new Vector3f(w, h, 0.08f), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(1.5f);
        });
    }

    /** Wolke i an ihre Position bringen, mit weicher Bewegung ueber {@code ticks}. */
    private void moveCloud(int i, int ticks) {
        BlockDisplay c = this.clouds.get(i);
        c.setInterpolationDelay(0);
        c.setInterpolationDuration(ticks);
        c.setTransformation(new Transformation(new Vector3f(this.cloudX[i] - 0.5f, 0f, 0f), new AxisAngle4f(),
                new Vector3f(CLOUD_W, CLOUD_H, 0.04f), new AxisAngle4f()));
    }

    /** Einmal pro Aufruf (alle 2 Ticks): Zustand anwenden, Wolken ziehen lassen. */
    void tick(Mode wanted) {
        this.age++;
        if (wanted == Mode.OFF) {
            remove();
            this.mode = Mode.OFF;
            return;
        }
        if (!valid()) spawn();
        boolean visible = wanted == Mode.ON || ThreadLocalRandom.current().nextInt(5) == 0;
        if (this.swirl != null) {
            boolean shown = !this.swirl.getItemStack().isEmpty();
            if (visible != shown) this.swirl.setItemStack(visible ? swirlItem() : ItemStack.empty());
        }
        for (int i = 0; i < this.parts.size(); i++) {
            Material m = visible ? this.partMaterial.get(i) : Material.AIR;
            BlockDisplay d = this.parts.get(i);
            if (d.getBlock().getMaterial() != m) d.setBlock(m.createBlockData());
        }
        for (BlockDisplay c : this.clouds) {
            Material m = visible ? Material.WHITE_CONCRETE : Material.AIR;
            if (c.getBlock().getMaterial() != m) c.setBlock(m.createBlockData());
        }
        // Wolken: alle 20 Aufrufe (40 Ticks) ein Stueck weiter, am rechten Rand zurueck nach links
        if (!this.clouds.isEmpty() && this.age % 20 == 0) {
            for (int i = 0; i < this.clouds.size(); i++) {
                float max = 2.5f - CLOUD_W + 0.4f;
                this.cloudX[i] += 0.35f;
                if (this.cloudX[i] > max) {
                    this.cloudX[i] = -2.5f - 0.2f;
                    moveCloud(i, 0);
                } else {
                    moveCloud(i, 40);
                }
            }
        }
        this.mode = wanted;
    }

    void remove() {
        for (BlockDisplay d : this.parts) if (d.isValid()) d.remove();
        for (BlockDisplay d : this.clouds) if (d.isValid()) d.remove();
        if (this.swirl != null && this.swirl.isValid()) this.swirl.remove();
        this.swirl = null;
        this.parts.clear();
        this.partMaterial.clear();
        this.clouds.clear();
    }
}
