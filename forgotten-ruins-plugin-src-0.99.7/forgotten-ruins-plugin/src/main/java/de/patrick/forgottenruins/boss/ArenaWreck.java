package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.dimension.ColosseumBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 0.68: Zerstoerung in Satans Arena – die Basaltsaeulen ({@link ColosseumBuilder#arenaPillarPlan}), fliegende Brocken,
 * Geroell und der Krater nach Satans Tod.
 * <p>
 * <b>Regel gegen Fallen</b> (in der Arena darf man weder abbauen noch bauen): Geroell liegt immer nur in einer Lage
 * direkt auf dem Sand (volle Bloecke oder Platten), nie gestapelt. So ist jede Stelle hoechstens einen Block hoeher als
 * ihr Nachbar, und man kommt ueberall heraus. Der Krater ist gestuft (je Ring einen Block tiefer).
 * <p>
 * Alles, was veraendert wird, merkt sich den alten Zustand: Niederlage, {@code /fr boss reparieren} oder ein neuer
 * Kampf stellen es wieder her; nach einem echten Sieg bleibt es ({@link #forget()}).
 */
final class ArenaWreck {

    private static final String CFG = "bosses.satan.pillars.";
    private static final double GRAVITY = 0.06;
    private static final Set<Material> PILLAR = Set.of(Material.BASALT, Material.POLISHED_BASALT, Material.BLACKSTONE,
            Material.BLACKSTONE_SLAB, Material.COBBLED_DEEPSLATE_SLAB);

    private record Debris(BlockDisplay display, Location pos, Vector vel, BlockData data, Vector3f axis, boolean rubble,
                          int[] life, float size) {
    }

    private record Hit(long at, Location center, double radius, Vector push, double power) {
    }

    private final World world;
    /** Hoehe der Fuesse auf dem Sand (der Sandblock liegt eine darunter). */
    private final int floor;
    /** Alter Zustand jedes veraenderten Blocks (erste Aenderung zaehlt). */
    private final Map<Long, BlockData> saved = new LinkedHashMap<>();
    /** Spalten mit Geroell (eine Lage). */
    private final Set<Long> rubble = new HashSet<>();
    /** Spalten, auf die kein Geroell faellt (Krater, liegende Keule). */
    private final Set<Long> reserved = new HashSet<>();
    private final List<Debris> debris = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    /** Spalten der Saeulen laut Bauplan (mit den Brocken am Fuss); nur dort wird etwas als Saeule zerstoert. */
    private final Set<Long> pillarCols = new HashSet<>();
    private boolean quiet;

    ArenaWreck(World world, int floor) {
        this.world = world;
        this.floor = floor;
        for (ColosseumBuilder.Pillar p : ColosseumBuilder.arenaPillarPlan(world.getSeed())) {
            int reach = (int) Math.ceil(p.radius() + 2.0);
            for (int x = p.x() - reach; x <= p.x() + reach; x++) {
                for (int z = p.z() - reach; z <= p.z() + reach; z++) {
                    if (Math.hypot(x - p.x(), z - p.z()) <= p.radius() + 2.0) this.pillarCols.add(col(x, z));
                }
            }
        }
    }

    /** Thron-Bastion und Tore bleiben immer heil (wie im Bauplan). */
    static boolean guarded(int x, int z) {
        if (Math.abs(x) <= 16 && z < -18) return true;
        if (Math.abs(x) <= 10 && z > 20) return true;
        return Math.abs(z) <= 10 && Math.abs(x) > 34;
    }

    World world() {
        return this.world;
    }

    int floor() {
        return this.floor;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private static long col(int x, int z) {
        return key(x, 0, z);
    }

    // =====================================================================
    // Bloecke setzen (mit Gedaechtnis)
    // =====================================================================

    /** Block aendern und den alten Zustand merken. */
    void set(Block b, BlockData data) {
        this.saved.putIfAbsent(key(b.getX(), b.getY(), b.getZ()), b.getBlockData());
        b.setBlockData(data, false);
    }

    private void clear(Block b) {
        set(b, Material.AIR.createBlockData());
    }

    /** Alles wiederherstellen (Niederlage, Reparatur, neuer Kampf). Liefert die Zahl der Bloecke. */
    int restore() {
        for (Debris d : this.debris) d.display().remove();
        this.debris.clear();
        this.hits.clear();
        List<Map.Entry<Long, BlockData>> list = new ArrayList<>(this.saved.entrySet());
        Collections.reverse(list);
        for (Map.Entry<Long, BlockData> e : list) {
            long k = e.getKey();
            int x = (int) (k >> 38), z = (int) ((k << 26) >> 38), y = (int) (k & 0xFFF);
            if (y >= 2048) y -= 4096;
            this.world.getBlockAt(x, y, z).setBlockData(e.getValue(), false);
        }
        int n = this.saved.size();
        this.saved.clear();
        this.rubble.clear();
        this.reserved.clear();
        return n;
    }

    /** Nach dem echten Sieg: die Schaeden bleiben fuer immer. */
    void forget() {
        this.saved.clear();
    }

    boolean hasChanges() {
        return !this.saved.isEmpty() || !this.debris.isEmpty();
    }

    void quiet(boolean on) {
        this.quiet = on;
    }

    void reserve(int x, int z) {
        this.reserved.add(col(x, z));
    }

    // =====================================================================
    // Saeulen
    // =====================================================================

    /** Gehoert dieser Block zu einer Saeule in der Arena (nicht Geroell, nicht der Sand)? */
    boolean isPillar(Block b) {
        int y = b.getY();
        if (y < this.floor || y > this.floor + 12) return false;
        if (!PILLAR.contains(b.getType())) return false;
        if (!this.pillarCols.contains(col(b.getX(), b.getZ())) || guarded(b.getX(), b.getZ())) return false;
        if (y == this.floor && this.rubble.contains(col(b.getX(), b.getZ()))) return false;
        if (!ColosseumBuilder.inArena(b.getX(), b.getZ()) || SatanCracks.nearPit(b.getX(), b.getZ())) return false;
        return true;
    }

    /**
     * Schlag gegen die Saeulen: jede Saeulenspalte im waagrechten Umkreis {@code radius} um {@code c} bricht nahe am Boden
     * (bei {@code power} >= 1 ganz unten), alles darueber fliegt als Brocken in Richtung {@code push} davon.
     * @return Zahl der zerstoerten Bloecke
     */
    int hit(Location c, double radius, Vector push, double power) {
        if (c == null || c.getWorld() != this.world || radius <= 0) return 0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int reach = (int) Math.ceil(radius);
        int cx = c.getBlockX(), cz = c.getBlockZ();
        int broken = 0;
        int shown = 0, maxShown = BalanceFile.i(CFG + "debris-per-hit", 36);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double dx = x + 0.5 - c.getX(), dz = z + 0.5 - c.getZ();
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) continue;
                int top = -1;
                for (int y = this.floor + 12; y >= this.floor; y--) {
                    if (isPillar(this.world.getBlockAt(x, y, z))) {
                        top = y;
                        break;
                    }
                }
                if (top < 0) continue;
                int cut = this.floor + (power >= 1 || r.nextDouble() < 0.55 ? 0 : r.nextInt(0, 2));
                Vector out = new Vector(dx, 0, dz);
                out = out.lengthSquared() < 1e-4 ? new Vector() : out.normalize();
                for (int y = cut; y <= top; y++) {
                    Block b = this.world.getBlockAt(x, y, z);
                    if (!isPillar(b)) continue;
                    BlockData data = b.getBlockData();
                    clear(b);
                    broken++;
                    if (shown < maxShown && this.debris.size() < BalanceFile.i(CFG + "max-debris", 220)) {
                        double up = 0.18 + 0.05 * (y - this.floor) + r.nextDouble(0, 0.25);
                        Vector v = (push == null ? new Vector() : push.clone().multiply(0.6 + r.nextDouble(0, 0.6)))
                                .add(out.clone().multiply(0.12 + r.nextDouble(0, 0.15)))
                                .add(new Vector(r.nextDouble(-0.08, 0.08), up, r.nextDouble(-0.08, 0.08)));
                        launch(b.getLocation().add(0.5, 0.5, 0.5), v, data, r.nextDouble() < BalanceFile.d(CFG + "rubble-share", 0.6));
                        shown++;
                    }
                }
                Location fx = new Location(this.world, x + 0.5, this.floor + 1, z + 0.5);
                this.world.spawnParticle(Particle.BLOCK, fx, 12, 0.4, 0.8, 0.4, 0, Material.BASALT.createBlockData());
                this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, fx, 2, 0.3, 0.6, 0.3, 0.02);
            }
        }
        if (broken > 0 && !this.quiet) {
            this.world.playSound(c, "minecraft:block.basalt.break", SoundCategory.BLOCKS, 2.5f, 0.6f);
            this.world.playSound(c, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 2.0f, 0.5f);
            if (broken > 6) this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 1.2f, 0.7f);
        }
        return broken;
    }

    /** Schlag spaeter ausfuehren (Risse, die sich ausbreiten). */
    void hitLater(Location c, double radius, Vector push, double power, int delayTicks) {
        this.hits.add(new Hit(this.world.getGameTime() + Math.max(0, delayTicks), c.clone(), radius, push, power));
    }

    /**
     * Ransaugen: der oberste Block der naechsten Saeulenspalte im Kegel reisst ab und fliegt ins Maul.
     * @return true, wenn ein Block abgerissen wurde
     */
    boolean tear(Location mouth, Location from, Vector forward, double range, double halfAngle) {
        Block best = null;
        double bd = Double.MAX_VALUE;
        int reach = (int) Math.ceil(range);
        int fx = from.getBlockX(), fz = from.getBlockZ();
        for (int x = fx - reach; x <= fx + reach; x++) {
            for (int z = fz - reach; z <= fz + reach; z++) {
                double dx = x + 0.5 - from.getX(), dz = z + 0.5 - from.getZ();
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > range || d < 1.5) continue;
                double ang = Math.acos(Math.max(-1, Math.min(1, (dx * forward.getX() + dz * forward.getZ()) / d)));
                if (ang > halfAngle) continue;
                for (int y = this.floor + 12; y >= this.floor; y--) {
                    Block b = this.world.getBlockAt(x, y, z);
                    if (!isPillar(b)) continue;
                    if (d < bd) {
                        bd = d;
                        best = b;
                    }
                    break;
                }
            }
        }
        if (best == null) return false;
        BlockData data = best.getBlockData();
        Location at = best.getLocation().add(0.5, 0.5, 0.5);
        clear(best);
        Vector v = mouth.toVector().subtract(at.toVector());
        double t = Math.max(6, v.length() / 0.9);
        launchTo(at, mouth, data, (int) Math.round(t));
        this.world.spawnParticle(Particle.BLOCK, at, 10, 0.3, 0.3, 0.3, 0, data);
        if (!this.quiet) this.world.playSound(at, "minecraft:block.basalt.break", SoundCategory.BLOCKS, 1.5f, 0.7f);
        return true;
    }

    /** Alle Saeulen zerbersten von {@code from} weg (Satans Tod). Liefert die Zahl der Bloecke. */
    int scatterAll(Location from, double speed) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Block> blocks = new ArrayList<>();
        for (int x = -41; x <= 41; x++) {
            for (int z = -26; z <= 26; z++) {
                if (!ColosseumBuilder.inArena(x, z)) continue;
                for (int y = this.floor; y <= this.floor + 12; y++) {
                    Block b = this.world.getBlockAt(x, y, z);
                    if (isPillar(b)) blocks.add(b);
                }
            }
        }
        Collections.shuffle(blocks);
        int max = BalanceFile.i(CFG + "max-debris", 220);
        for (Block b : blocks) {
            BlockData data = b.getBlockData();
            Location at = b.getLocation().add(0.5, 0.5, 0.5);
            clear(b);
            if (this.debris.size() >= max) {
                this.world.spawnParticle(Particle.BLOCK, at, 6, 0.3, 0.3, 0.3, 0, data);
                continue;
            }
            Vector away = at.toVector().subtract(from.toVector()).setY(0);
            double dist = away.length();
            away = dist < 1e-3 ? new Vector(1, 0, 0) : away.multiply(1 / dist);
            double s = speed * (0.55 + r.nextDouble(0, 0.6)) * Math.max(0.45, 1.0 - dist / 70.0);
            Vector v = away.multiply(s).add(new Vector(r.nextDouble(-0.1, 0.1), 0.35 + r.nextDouble(0, 0.4) + 0.04 * (b.getY() - this.floor),
                    r.nextDouble(-0.1, 0.1)));
            launch(at, v, data, true);
        }
        return blocks.size();
    }

    // =====================================================================
    // Brocken
    // =====================================================================

    /** Fliegender Brocken; landet er, wird er (bei {@code rubble}) zu Geroell. */
    void launch(Location at, Vector vel, BlockData data, boolean asRubble) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        float size = 0.55f + r.nextFloat() * 0.4f;
        BlockDisplay d = this.world.spawn(l, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(data);
            e.setTeleportDuration(1);
            e.setViewRange(1.5f);
            e.setTransformation(new Transformation(new Vector3f(-size / 2), new Quaternionf(), new Vector3f(size), new Quaternionf()));
        });
        Vector3f axis = new Vector3f(r.nextFloat() - 0.5f, r.nextFloat() - 0.5f, r.nextFloat() - 0.5f).normalize();
        this.debris.add(new Debris(d, l.clone(), vel.clone(), data, axis, asRubble, new int[]{0, 0}, size));
    }

    /** Brocken fliegt gerade zu {@code to} und vergeht dort (Ransaugen). */
    private void launchTo(Location from, Location to, BlockData data, int ticks) {
        Vector v = to.toVector().subtract(from.toVector()).multiply(1.0 / Math.max(1, ticks));
        launch(from, v, data, false);
        Debris d = this.debris.getLast();
        d.life()[1] = ticks;                                              // fester Flug ohne Schwerkraft
    }

    /** Jeden Tick: Brocken bewegen, geplante Schlaege ausfuehren. */
    void tick() {
        if (!this.hits.isEmpty()) {
            long now = this.world.getGameTime();
            for (Iterator<Hit> it = this.hits.iterator(); it.hasNext(); ) {
                Hit h = it.next();
                if (h.at() > now) continue;
                it.remove();
                hit(h.center(), h.radius(), h.push(), h.power());
            }
        }
        for (Iterator<Debris> it = this.debris.iterator(); it.hasNext(); ) {
            Debris d = it.next();
            if (step(d)) {
                d.display().remove();
                it.remove();
            }
        }
    }

    /** True = gelandet (oder vergangen). */
    private boolean step(Debris d) {
        int age = ++d.life()[0];
        if (!d.display().isValid() || age > 160) return true;
        int fixed = d.life()[1];
        if (fixed > 0) {                                                  // ins Maul gesaugt: gerade, schrumpft
            d.pos().add(d.vel());
            moveDisplay(d, age, Math.max(0.05f, 1f - (float) age / fixed));
            return age >= fixed;
        }
        d.vel().setY(d.vel().getY() - GRAVITY);
        d.vel().multiply(0.985);
        Location next = d.pos().clone().add(d.vel());
        int bx = next.getBlockX(), bz = next.getBlockZ();
        Block in = this.world.getBlockAt(bx, next.getBlockY(), bz);
        if (d.vel().getY() < 0 && (in.getType().isSolid() || in.isLiquid() || next.getY() < this.floor - 8)) {
            land(d, bx, bz, in);
            return true;
        }
        d.pos().setX(next.getX());
        d.pos().setY(next.getY());
        d.pos().setZ(next.getZ());
        moveDisplay(d, age, 1f);
        if (age % 3 == 0) this.world.spawnParticle(Particle.SMOKE, d.pos(), 1, 0.05, 0.05, 0.05, 0.005);
        return false;
    }

    private void moveDisplay(Debris d, int age, float scale) {
        Location to = d.pos().clone();
        to.setYaw(0);
        to.setPitch(0);
        d.display().teleport(to);
        if (age % 2 == 0) {
            float s = Math.max(0.03f, d.size() * scale);
            Quaternionf q = new Quaternionf().rotateAxis(age * 0.25f, d.axis());
            d.display().setInterpolationDelay(0);
            d.display().setInterpolationDuration(2);
            d.display().setTransformation(new Transformation(new Vector3f(-s / 2), q, new Vector3f(s), new Quaternionf()));
        }
    }

    private void land(Debris d, int bx, int bz, Block in) {
        Location at = new Location(this.world, bx + 0.5, in.getY() + 1, bz + 0.5);
        if (in.getType() == Material.LAVA) {
            this.world.spawnParticle(Particle.LAVA, at, 4, 0.3, 0.1, 0.3, 0);
            if (!this.quiet && ThreadLocalRandom.current().nextFloat() < 0.4f) {
                this.world.playSound(at, "minecraft:block.lava.extinguish", SoundCategory.BLOCKS, 0.8f, 1.2f);
            }
            return;
        }
        this.world.spawnParticle(Particle.BLOCK, at, 8, 0.3, 0.1, 0.3, 0, d.data());
        if (!this.quiet && ThreadLocalRandom.current().nextFloat() < 0.35f) {
            this.world.playSound(at, "minecraft:block.basalt.fall", SoundCategory.BLOCKS, 1.2f, 0.7f);
        }
        if (d.rubble()) placeRubble(bx, bz, d.data());
    }

    // =====================================================================
    // Geroell (eine Lage) und Krater
    // =====================================================================

    /**
     * Geroell auf den Sand legen: nur in der Arena, nicht am Lavaloch, nie auf anderem Geroell oder wo ein Spieler steht.
     * Ist die Spalte belegt, wird ein freier Nachbar genommen; sonst faellt nichts.
     */
    boolean placeRubble(int x, int z, BlockData from) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int[][] tries = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int i = 0; i < tries.length; i++) {
            int k = i == 0 ? 0 : 1 + r.nextInt(tries.length - 1);
            int px = x + tries[k][0], pz = z + tries[k][1];
            if (!rubbleOk(px, pz)) continue;
            Block b = this.world.getBlockAt(px, this.floor, pz);
            set(b, rubbleData(from, r));
            this.rubble.add(col(px, pz));
            return true;
        }
        return false;
    }

    private boolean rubbleOk(int x, int z) {
        long c = col(x, z);
        if (this.rubble.contains(c) || this.reserved.contains(c)) return false;
        if (ColosseumBuilder.ringDistance(x, z) > -2 || SatanCracks.nearPit(x, z) || guarded(x, z)) return false;
        Block feet = this.world.getBlockAt(x, this.floor, z);
        if (!feet.getType().isAir()) return false;                       // nur auf freien Sand
        if (!this.world.getBlockAt(x, this.floor - 1, z).getType().isSolid()) return false;
        if (!this.world.getBlockAt(x, this.floor + 1, z).getType().isAir()) return false;
        BoundingBox cell = new BoundingBox(x, this.floor, z, x + 1, this.floor + 2, z + 1);
        for (Player p : this.world.getPlayers()) if (p.getBoundingBox().overlaps(cell)) return false;
        return true;
    }

    private static BlockData rubbleData(BlockData from, ThreadLocalRandom r) {
        double h = r.nextDouble();
        Material m;
        if (h < 0.30) m = Material.BLACKSTONE_SLAB;
        else if (h < 0.42) m = Material.COBBLED_DEEPSLATE_SLAB;
        else if (h < 0.60) m = from != null && PILLAR.contains(from.getMaterial()) && from.getMaterial().isOccluding() ? from.getMaterial() : Material.BASALT;
        else if (h < 0.78) m = Material.BLACKSTONE;
        else if (h < 0.90) m = Material.COBBLED_DEEPSLATE;
        else m = Material.BASALT;
        BlockData d = m.createBlockData();
        if (d instanceof Slab s) s.setType(Slab.Type.BOTTOM);
        return d;
    }

    /**
     * Krater um {@code c} mit Radius {@code radius}: gestuft (aussen 1, dann 2 Bloecke tief), in der Mitte Lava am Grund,
     * am Rand versengter Boden. Von jeder Stufe kommt man mit einem Schritt auf die naechste. Die Spalten sind danach fuer
     * Geroell gesperrt. Liefert die Bloecke, die herausgerissen wurden (fuer Brocken).
     */
    List<Block> crater(Location c, double radius) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Block> out = new ArrayList<>();
        int top = this.floor - 1;                                         // Oberkante des Sands
        double lava = Math.max(1.2, radius * 0.36), deep = radius * 0.62, step = radius * 0.86;
        int reach = (int) Math.ceil(radius + 1.5);
        int cx = c.getBlockX(), cz = c.getBlockZ();
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double d = Math.hypot(x + 0.5 - c.getX(), z + 0.5 - c.getZ()) + r.nextDouble(-0.25, 0.25);
                if (d > radius + 1.3) continue;
                if (!ColosseumBuilder.inArena(x, z) || SatanCracks.nearPit(x, z) || guarded(x, z)) continue;
                this.reserved.add(col(x, z));
                // alles ueber dem Sand weg (Geroell, Reste)
                for (int y = this.floor + 3; y >= this.floor; y--) {
                    Block b = this.world.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) clear(b);
                }
                this.rubble.remove(col(x, z));
                if (d > radius) {                                         // Rand: versengt
                    set(this.world.getBlockAt(x, top, z), scorched(r, 0.25));
                    continue;
                }
                int depth = d < deep ? 3 : d < step ? 2 : 1;
                for (int y = top; y > top - depth; y--) {
                    Block b = this.world.getBlockAt(x, y, z);
                    if (y == top && b.getType().isSolid()) out.add(b);
                    clear(b);
                }
                int bottom = top - depth;
                if (d < lava) {                                           // Lava am Grund, darunter fest
                    set(this.world.getBlockAt(x, bottom, z), Material.LAVA.createBlockData());
                    set(this.world.getBlockAt(x, bottom - 1, z), r.nextFloat() < 0.5f ? Material.MAGMA_BLOCK.createBlockData()
                            : Material.BLACKSTONE.createBlockData());
                } else {
                    set(this.world.getBlockAt(x, bottom, z), scorched(r, d < deep ? 0.35 : 0.15));
                    Block under = this.world.getBlockAt(x, bottom - 1, z);
                    if (!under.getType().isSolid()) set(under, Material.BLACKSTONE.createBlockData());
                }
            }
        }
        return out;
    }

    private static BlockData scorched(ThreadLocalRandom r, double magma) {
        double h = r.nextDouble();
        Material m = h < magma ? Material.MAGMA_BLOCK : h < magma + 0.3 ? Material.BLACKSTONE
                : h < magma + 0.5 ? Material.BASALT : h < magma + 0.65 ? Material.NETHERRACK : Material.SMOOTH_BASALT;
        return m.createBlockData();
    }

    /** Lavaspur: Sandblock wird zu Magma (beim Abkuehlen zu versengtem Stein, siehe {@link #cool}). */
    boolean scorch(int x, int z) {
        if (!ColosseumBuilder.inArena(x, z) || SatanCracks.nearPit(x, z) || this.reserved.contains(col(x, z)) || guarded(x, z)) return false;
        Block b = this.world.getBlockAt(x, this.floor - 1, z);
        Block above = b.getRelative(0, 1, 0);
        if (!b.getType().isSolid() || b.getType() == Material.MAGMA_BLOCK || !above.isPassable() || above.isLiquid()) return false;
        set(b, Material.MAGMA_BLOCK.createBlockData());
        return true;
    }

    /** Lavaspuren erkalten: Magma wird zu Schwarzstein/Basalt, ein Teil glueht weiter. */
    void cool(List<Block> blocks) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Block b : blocks) {
            if (b.getType() != Material.MAGMA_BLOCK) continue;
            double h = r.nextDouble();
            set(b, (h < 0.2 ? Material.MAGMA_BLOCK : h < 0.6 ? Material.BLACKSTONE : h < 0.85 ? Material.BASALT
                    : Material.SMOOTH_BASALT).createBlockData());
            this.world.spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 2, 0.25, 0.05, 0.25, 0.01);
        }
    }

    /** Hoehe, auf der man an (x, z) steht (fuer die liegende Keule). */
    double standY(int x, int z) {
        for (int y = this.floor + 2; y >= this.floor - 5; y--) {
            Block b = this.world.getBlockAt(x, y, z);
            if ((b.getType().isSolid() || b.isLiquid()) && b.getRelative(0, 1, 0).isPassable()) {
                double h = b.getBoundingBox().getHeight();
                return y + (b.isLiquid() ? 0.9 : h <= 0 ? 1 : h);
            }
        }
        return this.floor;
    }
}
