package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.dimension.CathedralBuilder;
import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import org.bukkit.Bukkit;
import org.bukkit.ChunkSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paket 2E (AR21, 0.63): Ophaniels Angriffe beschaedigen die Inneneinrichtung der Kathedrale.
 * <p>
 * Zerstoerbar ist alles im Innenraum (CathedralPlan.inArena) vom Boden (Hoehe 0, Baenke) bis {@code max-height}
 * ueber dem Boden: Baenke, Deko, Leuchter, Saeulen und die Querhaus-Plattformen ("Seitenbalkone"). Geschuetzt bleiben
 * der Fussboden, die Aussenwaende (liegen ausserhalb von inArena), die beiden <b>Vierungspfeiler samt Uriel-Balkonen und
 * Treppen</b> (die "Hauptsaeulen"), die Chor-Empore mit Orgel und Wendeltreppen (z ab 31) sowie Truhen.
 * <p>
 * Jeder zerstoerte Block wird mit seinem vollen Zustand (Banner mit Mustern usw.) gemerkt. Bei einer Niederlage
 * ({@link BossFight#fail}) und beim Abschalten des Plugins kommt alles zurueck; nach einem Sieg bleiben die Schaeden.
 */
public final class CathedralDamage {

    private final Plugin plugin;
    private final World world;
    private final int floor;
    private final Map<Long, BlockState> saved = new LinkedHashMap<>();

    CathedralDamage(Plugin plugin, World world, int floor) {
        this.plugin = plugin;
        this.world = world;
        this.floor = floor;
    }

    World world() {
        return this.world;
    }

    int floor() {
        return this.floor;
    }

    public int changed() {
        return this.saved.size();
    }

    private static double cfg(String key, double def) {
        return BalanceFile.d("bosses.ophaniel.damage." + key, def);
    }

    static boolean enabled() {
        return BalanceFile.b("bosses.ophaniel.damage.enabled", true);
    }

    // =====================================================================
    // Was ist zerstoerbar?
    // =====================================================================

    /** Vierungspfeiler mit Eckbalkon und Treppe (Bauplan-Koordinaten), so grosszuegig, dass nichts davon bricht. */
    static boolean mainPier(int x, int z) {
        int ax = Math.abs(x);
        if (ax < 3 || ax > 17) return false;
        int north = CathedralPlan.CROSSING_Z1 - 2;                       // Balkon-Bezugspunkt an der Langhaus-Seite
        int south = CathedralPlan.CROSSING_Z0 + 3;                       // ... an der Chor-Seite
        return (z >= north - 6 && z <= north + 7) || (z >= south - 7 && z <= south + 6);
    }

    /** Geschuetzt (aber womoeglich fest): Hauptsaeulen, Empore, Boden, alles ausserhalb des Innenraums. */
    boolean protectedCell(int x, int y, int z) {
        int dy = y - this.floor;
        if (dy < 0 || dy > cfg("max-height", 18)) return true;
        if (!CathedralPlan.inArena(x, z)) return true;                  // Aussenwaende und alles draussen
        if (z >= CathedralBuilder.LOFT_Z0 - 2) return true;             // Chor-Empore, Orgel, Wendeltreppen, Turmhallen
        return mainPier(x, z);
    }

    boolean destroyable(Block b) {
        if (b.getType().isAir() || b.isLiquid()) return false;
        if (this.rubble.contains(key(b.getX(), b.getY(), b.getZ()))) return true;   // 0.66: Geroell am Boden
        if (chandelier(b) >= 0) return true;                              // 0.65: Kronleuchter, auch hoch oben
        if (protectedCell(b.getX(), b.getY(), b.getZ())) return false;
        Material m = b.getType();
        if (m == Material.BEDROCK || m == Material.BARRIER || m == Material.LIGHT) return false;
        return !(b.getState(false) instanceof Container);
    }

    /** Fest und nicht zerstoerbar: haelt fliegende Ringe auf (Hauptsaeulen, Aussenwand, Boden, Gewoelbe). */
    boolean barrier(Block b) {
        if (b.isPassable()) return false;
        return !destroyable(b);
    }

    // =====================================================================
    // Zerstoeren
    // =====================================================================

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /** 0.65: Nummer des Kronleuchters, zu dem der Block gehoert, oder -1. */
    int chandelier(Block b) {
        if (!BalanceFile.b("bosses.ophaniel.damage.chandeliers", true)) return -1;
        if (!CathedralPlan.inArena(b.getX(), b.getZ())) return -1;
        return CathedralBuilder.chandelierAt(b.getX(), b.getY() - this.floor, b.getZ(), b.getType());
    }

    /**
     * 0.65: Ein Treffer am Kronleuchter laesst den ganzen Leuchter herabstuerzen: alle seine Teile verschwinden (gemerkt),
     * Truemmer regnen als Partikel herab, es klirrt.
     */
    private void dropChandelier(int id) {
        int[] box = CathedralBuilder.chandelierBox(id);
        List<Location> parts = new ArrayList<>();
        for (int x = box[0]; x <= box[1]; x++) {
            for (int dy = box[2]; dy <= box[3]; dy++) {
                for (int z = box[4]; z <= box[5]; z++) {
                    Block n = this.world.getBlockAt(x, this.floor + dy, z);
                    if (n.getType().isAir() || CathedralBuilder.chandelierAt(x, dy, z, n.getType()) != id) continue;
                    this.saved.putIfAbsent(key(n.getX(), n.getY(), n.getZ()), n.getState());
                    BlockData data = n.getBlockData();
                    n.setType(Material.AIR, false);
                    if (parts.size() < 40 && ThreadLocalRandom.current().nextInt(3) == 0) {
                        Location l = n.getLocation().add(0.5, 0.5, 0.5);
                        parts.add(l);
                        this.world.spawnParticle(Particle.BLOCK, l, 6, 0.3, 0.3, 0.3, 0, data);
                        this.world.spawnParticle(Particle.FALLING_DUST, l, 3, 0.3, 0.2, 0.3, 0, data);
                    }
                }
            }
        }
        if (parts.isEmpty()) return;
        Location c = parts.get(parts.size() / 2);
        this.world.playSound(c, "minecraft:block.chain.break", SoundCategory.HOSTILE, 2.5f, 0.6f);
        this.world.playSound(c, "minecraft:block.glass.break", SoundCategory.HOSTILE, 2.5f, 0.7f);
        this.world.playSound(c, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 1.4f, 0.6f);
        this.world.spawnParticle(Particle.LAVA, c, 8, 1.5, 0.5, 1.5, 0);           // Kerzenglut
    }

    /** Einen Block entfernen (gemerkt), ohne Physik; lose Anbauten (Teppiche, Kerzen, Laternen, Banner) gehen mit. */
    boolean breakBlock(Block b, boolean effects) {
        if (!destroyable(b)) return false;
        ensureModel();
        int chand = chandelier(b);
        if (chand >= 0) {
            dropChandelier(chand);
            return true;
        }
        BlockData data = b.getBlockData();
        long k = key(b.getX(), b.getY(), b.getZ());
        this.saved.putIfAbsent(k, b.getState());
        b.setType(Material.AIR, false);
        removed(k);
        if (effects) {
            Location c = b.getLocation().add(0.5, 0.5, 0.5);
            this.world.spawnParticle(Particle.BLOCK, c, 10, 0.3, 0.3, 0.3, 0, data);
        }
        loose(b, 2);
        return true;
    }

    private void loose(Block b, int depth) {
        if (depth <= 0) return;
        for (int[] d : new int[][]{{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) {
            Block n = b.getRelative(d[0], d[1], d[2]);
            Material m = n.getType();
            if (m.isAir() || m.isSolid() || n.isLiquid() || !destroyable(n)) continue;
            this.saved.putIfAbsent(key(n.getX(), n.getY(), n.getZ()), n.getState());
            n.setType(Material.AIR, false);
            loose(n, depth - 1);
        }
    }

    /**
     * Kugel zerstoeren: innen sicher, nach aussen mit sinkender Wahrscheinlichkeit ("teils zerstoert").
     * @param solidFrom ab diesem Anteil des Radius nur noch mit Wahrscheinlichkeit
     * @return Zahl der zerstoerten Bloecke
     */
    int breakSphere(Location c, double radius, double solidFrom) {
        if (!enabled() || radius <= 0) return 0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = 0, cx = c.getBlockX(), cy = c.getBlockY(), cz = c.getBlockZ(), ri = (int) Math.ceil(radius);
        for (int x = cx - ri; x <= cx + ri; x++) {
            for (int y = cy - ri; y <= cy + ri; y++) {
                for (int z = cz - ri; z <= cz + ri; z++) {
                    double d = Math.sqrt(sq(x + 0.5 - c.getX()) + sq(y + 0.5 - c.getY()) + sq(z + 0.5 - c.getZ())) / radius;
                    if (d > 1) continue;
                    if (d > solidFrom && r.nextDouble() > 1 - (d - solidFrom) / Math.max(0.01, 1 - solidFrom)) continue;
                    if (breakBlock(this.world.getBlockAt(x, y, z), r.nextInt(3) == 0)) n++;
                }
            }
        }
        if (n > 0) crumbleSound(c, n);
        return n;
    }

    /** Senkrechter Zylinder (Lichtsaeule): von {@code y0} bis {@code y1}. */
    int breakColumn(Location base, double radius, int y0, int y1) {
        if (!enabled()) return 0;
        int n = 0, ri = (int) Math.ceil(radius);
        for (int x = base.getBlockX() - ri; x <= base.getBlockX() + ri; x++) {
            for (int z = base.getBlockZ() - ri; z <= base.getBlockZ() + ri; z++) {
                if (sq(x + 0.5 - base.getX()) + sq(z + 0.5 - base.getZ()) > radius * radius) continue;
                for (int y = y0; y <= y1; y++) {
                    if (breakBlock(this.world.getBlockAt(x, y, z), (y & 3) == 0)) n++;
                }
            }
        }
        if (n > 0) crumbleSound(base.clone().add(0, 2, 0), n);
        return n;
    }

    /** Scheibe eines fliegenden Rings: Zellen im Abstand {@code radius} von der Mitte und hoechstens {@code half} von der Ebene. */
    int breakDisc(Location c, Vector3f normal, double radius, double half) {
        if (!enabled()) return 0;
        int n = 0, ri = (int) Math.ceil(radius);
        for (int x = c.getBlockX() - ri; x <= c.getBlockX() + ri; x++) {
            for (int y = c.getBlockY() - ri; y <= c.getBlockY() + ri; y++) {
                for (int z = c.getBlockZ() - ri; z <= c.getBlockZ() + ri; z++) {
                    double dx = x + 0.5 - c.getX(), dy = y + 0.5 - c.getY(), dz = z + 0.5 - c.getZ();
                    double plane = dx * normal.x + dy * normal.y + dz * normal.z;
                    if (Math.abs(plane) > half || dx * dx + dy * dy + dz * dz > radius * radius) continue;
                    if (breakBlock(this.world.getBlockAt(x, y, z), true)) n++;
                }
            }
        }
        if (n > 0) crumbleSound(c, n);
        return n;
    }

    private void crumbleSound(Location c, int n) {
        this.world.playSound(c, "minecraft:block.stone.break", SoundCategory.BLOCKS, Math.min(2.5f, 0.8f + n * 0.08f), 0.7f);
        if (n >= 6) this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 0.7f, 1.4f);
    }


    // =====================================================================
    // 0.66 (AR21): Statik – was keine Stuetze mehr hat, stuerzt ein; Geroell bleibt am Boden liegen
    // =====================================================================

    /*
     * Modell: alle festen, zerstoerbaren Bloecke des Innenraums (ohne Kronleuchter), einmal beim ersten Schaden aus der
     * Welt gelesen. Stuetze ("Abstand") wie bei einem Geruest: ein Block, der auf festem, nicht zerstoerbarem Grund steht
     * (Kirchenboden, Hauptsaeulen, ...), hat Abstand 0; nach oben bleibt der Abstand gleich (Saeule), seitlich und nach
     * unten kommt 1 dazu. Waende halten seitlich nichts. Nach einem Schaden faellt jeder Block, dessen Abstand groesser
     * ist als {@code collapse-span} und als sein Abstand im unbeschaedigten Zustand (so bleibt alles stehen, was schon
     * vorher nur an der Wand hing).
     */
    private Set<Long> model;
    private Map<Long, Integer> base;
    private boolean checkPending;
    /** Geroellbloecke am Boden: immer zerstoerbar, beim Reparieren wieder weg. */
    private final Set<Long> rubble = new HashSet<>();

    private static boolean collapseOn() {
        return BalanceFile.b("bosses.ophaniel.damage.collapse", true);
    }

    private void resetStatics() {
        this.model = null;
        this.base = null;
        this.rubble.clear();
    }

    private static int kx(long k) {
        int x = (int) (k >>> 38);
        return (x << 6) >> 6;
    }

    private static int kz(long k) {
        int z = (int) ((k >>> 12) & 0x3FFFFFF);
        return (z << 6) >> 6;
    }

    private static int ky(long k) {
        return (int) (k & 0xFFF);
    }

    private static boolean containerType(Material m) {
        String n = m.name();
        return n.endsWith("CHEST") || n.endsWith("SHULKER_BOX") || n.equals("BARREL") || n.equals("HOPPER")
                || n.equals("DISPENSER") || n.equals("DROPPER") || n.endsWith("FURNACE") || n.equals("SMOKER")
                || n.equals("CHISELED_BOOKSHELF") || n.equals("DECORATED_POT") || n.equals("CRAFTER");
    }

    /** Fester, zerstoerbarer Bauteil (Teil der Statik)? */
    private boolean structural(int x, int y, int z, Material m) {
        if (m.isAir() || !m.isSolid() || containerType(m)) return false;
        if (m == Material.BEDROCK || m == Material.BARRIER || m == Material.LIGHT) return false;
        if (protectedCell(x, y, z)) return false;
        return CathedralBuilder.chandelierAt(x, y - this.floor, z, m) < 0;
    }

    /** Modell beim ersten Schaden einlesen (Chunk-Abzuege, schnell). */
    private void ensureModel() {
        if (this.model != null || !collapseOn()) return;
        long t0 = System.nanoTime();
        Set<Long> cells = new HashSet<>();
        Set<Long> anchors = new HashSet<>();
        Map<Long, ChunkSnapshot> chunks = new HashMap<>();
        int maxDy = (int) cfg("max-height", 18);
        int x0 = -CathedralPlan.TRANSEPT_HALF, x1 = CathedralPlan.TRANSEPT_HALF;
        int z0 = CathedralPlan.APSE_Z - CathedralPlan.AMBULATORY_R, z1 = CathedralPlan.FACADE_Z;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!CathedralPlan.inArena(x, z)) continue;
                long ck = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xFFFFFFFFL);
                final int cx = x >> 4, cz = z >> 4;
                ChunkSnapshot snap = chunks.computeIfAbsent(ck, q -> this.world.getChunkAt(cx, cz).getChunkSnapshot(false, false, false));
                boolean belowSolid = true;                                     // Kirchenboden
                for (int dy = 0; dy <= maxDy; dy++) {
                    int y = this.floor + dy;
                    Material m = snap.getBlockType(x & 15, y, z & 15);
                    boolean st = structural(x, y, z, m);
                    if (st) {
                        long k = key(x, y, z);
                        cells.add(k);
                        if (belowSolid) anchors.add(k);
                        belowSolid = false;                                    // traegt nur ueber das Modell (Saeule), nicht als Stuetze
                    } else {
                        // fest und nicht zerstoerbar (Hauptsaeule, Empore ...) traegt; Kronleuchter, Truhen tragen nicht
                        belowSolid = m.isSolid() && !containerType(m) && CathedralBuilder.chandelierAt(x, dy, z, m) < 0;
                    }
                }
            }
        }
        this.model = cells;
        this.anchorsAtStart = anchors;
        this.base = distances(cells, anchors);
        plugin.getLogger().fine("Kathedrale: Statik " + cells.size() + " Bloecke in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
    }

    private Set<Long> anchorsAtStart;

    /** 0-1-Breitensuche: Abstand zur naechsten Stuetze (nach oben 0, seitlich/unten 1). */
    private static Map<Long, Integer> distances(Set<Long> cells, Set<Long> anchors) {
        Map<Long, Integer> dist = new HashMap<>(cells.size() * 2);
        ArrayDeque<long[]> dq = new ArrayDeque<>();
        for (long a : anchors) {
            if (!cells.contains(a)) continue;
            dist.put(a, 0);
            dq.add(new long[]{a, 0});
        }
        int[][] dirs = {{1, 0, 0, 1}, {-1, 0, 0, 1}, {0, 0, 1, 1}, {0, 0, -1, 1}, {0, 1, 0, 0}, {0, -1, 0, 1}};
        while (!dq.isEmpty()) {
            long[] p = dq.pollFirst();
            Integer cur = dist.get(p[0]);
            if (cur != null && cur < p[1]) continue;
            int x = kx(p[0]), y = ky(p[0]), z = kz(p[0]);
            for (int[] d : dirs) {
                long n = key(x + d[0], y + d[1], z + d[2]);
                if (!cells.contains(n)) continue;
                long nd = p[1] + d[3];
                Integer old = dist.get(n);
                if (old != null && old <= nd) continue;
                dist.put(n, (int) nd);
                if (d[3] == 0) dq.addFirst(new long[]{n, nd});
                else dq.addLast(new long[]{n, nd});
            }
        }
        return dist;
    }

    /** Ein Block des Modells ist weg: Statik pruefen (kurz verzoegert, gesammelt). */
    private void removed(long k) {
        if (this.model == null || !this.model.remove(k)) return;
        if (this.checkPending) return;
        this.checkPending = true;
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.checkPending = false;
            checkSupport();
        }, Math.max(1L, Math.round(cfg("collapse-delay-ticks", 8))));
    }

    /** Was keine Stuetze mehr hat, stuerzt ein. */
    void checkSupport() {
        if (this.model == null || this.base == null || !collapseOn()) return;
        Map<Long, Integer> now = distances(this.model, this.anchorsAtStart);
        int span = (int) Math.round(cfg("collapse-span", 4));
        List<Long> fall = new ArrayList<>();
        for (long k : this.model) {
            Integer b = this.base.get(k);
            if (b == null) continue;                                          // hing schon vorher nur an der Wand
            Integer d = now.get(k);
            if (d == null || d > Math.max(span, b)) fall.add(k);
        }
        if (!fall.isEmpty()) collapse(fall);
    }

    private static final Material[] RUBBLE_FULL = {Material.CALCITE, Material.DIORITE, Material.SMOOTH_QUARTZ, Material.CALCITE};
    private static final Material[] RUBBLE_SLAB = {Material.SMOOTH_QUARTZ_SLAB, Material.DIORITE_SLAB, Material.POLISHED_DIORITE_SLAB};

    private void collapse(List<Long> fall) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Map<Long, Integer> columns = new LinkedHashMap<>();                   // (x,z) -> Zahl der Bloecke
        Map<Long, Integer> lowest = new HashMap<>();                            // (x,z) -> unterster einstuerzender Block
        Map<Long, BlockData> sample = new HashMap<>();
        List<BlockDisplay> falling = new ArrayList<>();
        double sx = 0, sy = 0, sz = 0;
        int maxFall = 0;
        for (long k : fall) {
            Block b = this.world.getBlockAt(kx(k), ky(k), kz(k));
            this.model.remove(k);
            if (b.getType().isAir()) continue;
            BlockData data = b.getBlockData();
            this.saved.putIfAbsent(k, b.getState());
            b.setType(Material.AIR, false);
            loose(b, 2);
            long col = key(kx(k), 0, kz(k));
            columns.merge(col, 1, Integer::sum);
            lowest.merge(col, ky(k), Math::min);
            if (data.getMaterial().isOccluding()) sample.putIfAbsent(col, data);
            sx += b.getX();
            sy += b.getY();
            sz += b.getZ();
            int h = b.getY() - this.floor;
            maxFall = Math.max(maxFall, h);
            // fallende Truemmer zeigen (nicht jeden Block, sonst zu viele Objekte)
            if (falling.size() < cfg("collapse-show", 70) && r.nextInt(3) == 0) {
                Location at = b.getLocation();
                BlockDisplay disp = this.world.spawn(at, BlockDisplay.class, e -> {
                    e.setPersistent(false);
                    e.setBlock(data);
                    e.setViewRange(2.0f);
                });
                falling.add(disp);
                int ticks = Math.max(4, (int) Math.round(Math.sqrt(2.0 * Math.max(1, h) / 0.08)));
                float drop = (float) Math.max(0, h - 0.6);
                float spin = (float) ((r.nextDouble() - 0.5) * 1.6);
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (!disp.isValid()) return;
                    disp.setInterpolationDelay(0);
                    disp.setInterpolationDuration(ticks);
                    disp.setTransformation(new Transformation(new Vector3f(0, -drop, 0), new AxisAngle4f(spin, 1, 0, 1),
                            new Vector3f(0.9f), new AxisAngle4f()));
                }, 2L);
                Bukkit.getScheduler().runTaskLater(this.plugin, disp::remove, ticks + 3L);
            }
        }
        if (columns.isEmpty()) return;
        int n = fall.size();
        Location c = new Location(this.world, sx / n + 0.5, sy / n + 0.5, sz / n + 0.5);
        this.world.playSound(c, "minecraft:block.stone.break", SoundCategory.BLOCKS, 3.0f, 0.5f);
        this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 1.6f, 0.7f);
        this.world.playSound(c, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 3.0f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, c, Math.min(200, n * 2), 2.5, 1.0, 2.5, 0, Material.CALCITE.createBlockData());

        // Spieler unter dem Einsturz treffen
        double hit = this.quietCollapse ? 0 : cfg("collapse-damage", 6);
        if (hit > 0) {
            for (Player p : this.world.getPlayers()) {
                if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
                Location l = p.getLocation();
                for (int dx = -1; dx <= 1; dx++) {
                    boolean done = false;
                    for (int dz = -1; dz <= 1; dz++) {
                        Integer low = lowest.get(key(l.getBlockX() + dx, 0, l.getBlockZ() + dz));
                        if (low != null && low > l.getY() + 1.0) {
                            p.damage(hit);
                            done = true;
                            break;
                        }
                    }
                    if (done) break;
                }
            }
        }

        // Geroell landet am Boden
        int fallTicks = Math.max(4, (int) Math.round(Math.sqrt(2.0 * Math.max(1, maxFall) / 0.08)));
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            int maxPile = Math.max(1, (int) Math.round(cfg("rubble-height", 2)));
            double share = cfg("rubble-share", 0.6);
            Location land = null;
            for (Map.Entry<Long, Integer> e : columns.entrySet()) {
                int x = kx(e.getKey()), z = kz(e.getKey());
                int pile = Math.min(maxPile, (int) Math.round(e.getValue() * share + r.nextDouble() * 0.6));
                if (pile <= 0) continue;
                BlockData own = sample.get(e.getKey());
                int placed = 0;
                for (int dy = 0; dy <= maxPile + 2 && placed < pile; dy++) {
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (!b.getType().isAir() && !(b.isPassable() && !b.isLiquid())) continue;   // liegt schon etwas: darauf
                    if (!CathedralPlan.inArena(x, z) || protectedCell(x, b.getY(), z)) break;
                    if (occupied(b)) break;
                    if (dy > 0 && this.world.getBlockAt(x, b.getY() - 1, z).isPassable()) break;   // nicht in der Luft
                    boolean top = placed == pile - 1;
                    long k = key(x, b.getY(), z);
                    this.saved.putIfAbsent(k, b.getState());
                    BlockData data;
                    if (top && r.nextDouble() < 0.6) data = RUBBLE_SLAB[r.nextInt(RUBBLE_SLAB.length)].createBlockData();
                    else if (own != null && r.nextBoolean()) data = own;
                    else data = RUBBLE_FULL[r.nextInt(RUBBLE_FULL.length)].createBlockData();
                    b.setBlockData(data, false);
                    this.rubble.add(k);
                    placed++;
                    if (land == null) land = b.getLocation().add(0.5, 0.5, 0.5);
                }
            }
            Location at = land != null ? land : new Location(this.world, c.getX(), this.floor + 0.5, c.getZ());
            this.world.playSound(at, "minecraft:block.anvil.land", SoundCategory.BLOCKS, 1.6f, 0.5f);
            this.world.playSound(at, "minecraft:block.stone.fall", SoundCategory.BLOCKS, 3.0f, 0.6f);
            this.world.spawnParticle(Particle.BLOCK, new Location(this.world, c.getX(), this.floor + 0.3, c.getZ()),
                    Math.min(240, n * 3), 3.0, 0.2, 3.0, 0, Material.CALCITE.createBlockData());
            this.world.spawnParticle(Particle.POOF, new Location(this.world, c.getX(), this.floor + 0.6, c.getZ()),
                    Math.min(60, n), 3.0, 0.4, 3.0, 0.02);
        }, fallTicks + 1L);
    }

    // =====================================================================
    // TP9 (0.67.1): Ophaniels Tod reisst Hauptsaeulen und Vierungsturm ein, Krater unter dem Ring
    // =====================================================================

    /** Einsturz ohne Schaden an Spielern (Ophaniels Tod). */
    private boolean quietCollapse;

    void quiet(boolean on) {
        this.quietCollapse = on;
    }

    /**
     * Erzwungen entfernen (gemerkt), auch Hauptsaeulen, Gewoelbe und Dach. Nie: Boden, Chor-Empore/Orgel, Behaelter,
     * Grundgestein, Barrieren.
     */
    boolean forceBreak(Block b) {
        Material m = b.getType();
        if (m.isAir() || b.isLiquid()) return false;
        if (b.getY() < this.floor) return false;
        if (b.getZ() >= CathedralBuilder.LOFT_Z0 - 2) return false;
        if (m == Material.BEDROCK || m == Material.BARRIER) return false;
        if (b.getState(false) instanceof Container) return false;
        ensureModel();
        long k = key(b.getX(), b.getY(), b.getZ());
        this.saved.putIfAbsent(k, b.getState());
        b.setType(Material.AIR, false);
        removed(k);
        loose(b, 1);
        return true;
    }

    /**
     * Alles, was Ophaniels Sog verschlingt: die Hauptsaeulen der Vierung samt Balkonen und Treppen (bis {@code roofFrom}
     * ueber dem Boden), darueber Gewoelbe, Vierungsturm und Dach im Zylinder {@code roofRadius} um die Vierung; dazwischen
     * der Radleuchter (Radius 7). Sortiert nach Abstand zum Kern (Nahes zuerst).
     */
    List<Block> deathCells(Location core, double cx, double cz, double roofRadius, int roofFrom) {
        List<Block> out = new ArrayList<>();
        int maxDy = CathedralPlan.MAX_HEIGHT + 2;
        int ri = (int) Math.ceil(Math.max(roofRadius, 18));
        for (int x = (int) Math.floor(cx) - ri; x <= (int) Math.floor(cx) + ri; x++) {
            for (int z = (int) Math.floor(cz) - ri; z <= (int) Math.floor(cz) + ri; z++) {
                double h = Math.sqrt(sq(x + 0.5 - cx) + sq(z + 0.5 - cz));
                boolean pier = mainPier(x, z);
                for (int dy = 0; dy <= maxDy; dy++) {
                    boolean take;
                    if (dy < roofFrom) take = pier || (dy >= 12 && h <= 7);
                    else take = h <= roofRadius;
                    if (!take) continue;
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (b.getType().isAir() || b.isLiquid()) continue;
                    out.add(b);
                }
            }
        }
        double qx = core.getX(), qy = core.getY(), qz = core.getZ();
        out.sort((a, b) -> Double.compare(sq(a.getX() + 0.5 - qx) + sq(a.getY() + 0.5 - qy) + sq(a.getZ() + 0.5 - qz),
                sq(b.getX() + 0.5 - qx) + sq(b.getY() + 0.5 - qy) + sq(b.getZ() + 0.5 - qz)));
        return out;
    }

    /**
     * Rand des Lochs stuerzt ein: Gewoelbe und Dach im Ring {@code rIn}..{@code rOut} um die Vierung, mit der Chance
     * {@code share} je Block; Truemmer fallen herab und bleiben als Geroell liegen. Kein Schaden an Spielern.
     */
    int roofCollapse(double cx, double cz, double rIn, double rOut, int fromDy, int toDy, double share) {
        ensureModel();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Long> fall = new ArrayList<>();
        int ri = (int) Math.ceil(rOut);
        for (int x = (int) Math.floor(cx) - ri; x <= (int) Math.floor(cx) + ri; x++) {
            for (int z = (int) Math.floor(cz) - ri; z <= (int) Math.floor(cz) + ri; z++) {
                double h = Math.sqrt(sq(x + 0.5 - cx) + sq(z + 0.5 - cz));
                if (h < rIn || h > rOut) continue;
                if (z >= CathedralBuilder.LOFT_Z0 - 2) continue;
                // innen sicher, nach aussen seltener: ausgefranster Rand
                double chance = share * (1 - 0.7 * (h - rIn) / Math.max(1, rOut - rIn));
                for (int dy = fromDy; dy <= toDy; dy++) {
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    Material m = b.getType();
                    if (m.isAir() || b.isLiquid() || m == Material.BEDROCK || m == Material.BARRIER) continue;
                    if (b.getState(false) instanceof Container) continue;
                    if (r.nextDouble() > chance) continue;
                    fall.add(key(x, b.getY(), z));
                }
            }
        }
        if (fall.isEmpty()) return 0;
        boolean was = this.quietCollapse;
        this.quietCollapse = true;
        try {
            collapse(fall);
        } finally {
            this.quietCollapse = was;
        }
        return fall.size();
    }

    /**
     * Kleiner Krater im Boden: Mitte zwei Bloecke tief, aussen einer; am Rand Geroell und Risse. Gemerkt (Testkampf und
     * Niederlage stellen ihn wieder her).
     */
    void crater(Location c, double radius) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int ri = (int) Math.ceil(radius + 1.5);
        int fy = this.floor - 1;
        Block probe = this.world.getBlockAt(c.getBlockX(), fy, c.getBlockZ());
        BlockData floorData = probe.getBlockData();
        for (int x = c.getBlockX() - ri; x <= c.getBlockX() + ri; x++) {
            for (int z = c.getBlockZ() - ri; z <= c.getBlockZ() + ri; z++) {
                double d = Math.sqrt(sq(x + 0.5 - c.getX()) + sq(z + 0.5 - c.getZ())) + r.nextDouble() * 0.4;
                if (d <= radius) {
                    int depth = d <= radius * 0.5 ? 2 : 1;
                    for (int i = 0; i < depth; i++) {
                        Block b = this.world.getBlockAt(x, fy - i, z);
                        if (b.getType() == Material.BEDROCK) continue;
                        this.saved.putIfAbsent(key(x, b.getY(), z), b.getState());
                        b.setType(Material.AIR, false);
                    }
                    // Kratergrund: zerbroechelter Stein
                    Block bottom = this.world.getBlockAt(x, fy - depth, z);
                    if (bottom.getType() != Material.BEDROCK) {
                        this.saved.putIfAbsent(key(x, bottom.getY(), z), bottom.getState());
                        Material m = switch (r.nextInt(4)) {
                            case 0 -> Material.GRAVEL;
                            case 1 -> Material.COBBLED_DEEPSLATE;
                            case 2 -> Material.TUFF;
                            default -> Material.CALCITE;
                        };
                        bottom.setType(m, false);
                    }
                    // Luft darueber frei (Teppiche, Kerzen)
                    Block above = this.world.getBlockAt(x, this.floor, z);
                    if (!above.getType().isAir() && above.isPassable()) {
                        this.saved.putIfAbsent(key(x, above.getY(), z), above.getState());
                        above.setType(Material.AIR, false);
                    }
                } else if (d <= radius + 1.5) {
                    // Rand: aufgeworfene Platten und Risse
                    Block top = this.world.getBlockAt(x, this.floor, z);
                    Block ground = this.world.getBlockAt(x, fy, z);
                    if (r.nextDouble() < 0.45 && (top.getType().isAir() || top.isPassable()) && !occupied(top)) {
                        this.saved.putIfAbsent(key(x, top.getY(), z), top.getState());
                        top.setBlockData(RUBBLE_SLAB[r.nextInt(RUBBLE_SLAB.length)].createBlockData(), false);
                        this.rubble.add(key(x, top.getY(), z));
                    } else if (r.nextDouble() < 0.4 && ground.getType().isSolid()) {
                        this.saved.putIfAbsent(key(x, ground.getY(), z), ground.getState());
                        ground.setType(r.nextBoolean() ? Material.CRACKED_STONE_BRICKS : Material.TUFF, false);
                    }
                }
            }
        }
        Location at = c.clone().add(0, 0.3, 0);
        this.world.spawnParticle(Particle.BLOCK, at, 160, radius * 0.6, 0.3, radius * 0.6, 0, floorData);
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at, 20, radius * 0.5, 0.2, radius * 0.5, 0.02);
        this.world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 2.5f, 0.5f);
        this.world.playSound(at, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 3.0f, 0.5f);
    }

    private static final Material[] PILE_FULL = {Material.CALCITE, Material.DIORITE, Material.SMOOTH_QUARTZ,
            Material.POLISHED_DIORITE, Material.QUARTZ_BRICKS, Material.CALCITE, Material.DIORITE, Material.COBBLESTONE};
    private static final Material[] PILE_TOP = {Material.SMOOTH_QUARTZ_SLAB, Material.DIORITE_SLAB,
            Material.POLISHED_DIORITE_SLAB, Material.COBBLESTONE_SLAB};

    private static boolean higherNeighbour(int[][] h, int i, int j, int out, int wall) {
        int n = h.length;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int a = i + d[0], b = j + d[1];
            if (a < 0 || b < 0 || a >= n || b >= n) continue;
            if (h[a][b] == out || h[a][b] == wall) continue;
            if (h[a][b] > h[i][j]) return true;
        }
        return false;
    }

    /**
     * 0.67.5: Geroell in einer Spalte faellt nach unten, bis es auf dem Boden bzw. auf anderem Geroell liegt (keine
     * schwebenden Brocken, wenn die Deko darunter zerstoert wurde). Platten und Stufen im Geroell werden zu vollen
     * Bloecken, damit keine 1,5-Block-Stufen entstehen.
     */
    private void settle(int x, int z, int cap) {
        List<BlockData> stack = new ArrayList<>();
        for (int dy = 0; dy <= cap + 3; dy++) {
            Block b = this.world.getBlockAt(x, this.floor + dy, z);
            long k = key(x, b.getY(), z);
            if (!this.rubble.contains(k) || b.getType().isAir()) continue;
            BlockData data = b.getBlockData();
            if (data instanceof org.bukkit.block.data.type.Slab || data instanceof org.bukkit.block.data.type.Stairs) {
                data = RUBBLE_FULL[ThreadLocalRandom.current().nextInt(RUBBLE_FULL.length)].createBlockData();
            }
            stack.add(data);
            this.saved.putIfAbsent(k, b.getState());
            b.setType(Material.AIR, false);
            this.rubble.remove(k);
        }
        int dy = 0;
        for (BlockData data : stack) {
            Block b = this.world.getBlockAt(x, this.floor + dy, z);
            while (dy <= cap + 3 && !(b.getType().isAir() || b.isPassable())) {      // feste Reste ueberspringen
                dy++;
                b = this.world.getBlockAt(x, this.floor + dy, z);
            }
            if (dy > cap + 3) break;
            long k = key(x, b.getY(), z);
            this.saved.putIfAbsent(k, b.getState());
            b.setBlockData(data, false);
            this.rubble.add(k);
            dy++;
        }
    }

    /**
     * 0.67.2/0.67.3: Das eingestuerzte Dach liegt als grosser Schutthaufen in der Vierung. Truemmer regnen herab; wenn
     * sie unten sind (nach dem Geroell vom eingestuerzten Rand), wird der Haufen gesetzt:
     * <ul>
     *   <li>Deko am Boden (Baenke, Teppiche, Kerzen ...) im ganzen Bereich wird zerstoert (0.67.3)</li>
     *   <li>Hoehenprofil: an der freien Mitte (Krater, Ring) 0, steigt zur Mitte des Rings an, faellt nach aussen ab</li>
     *   <li>keine Fallen: benachbarte Saeulen unterscheiden sich hoechstens um einen Block, Mulden werden aufgefuellt –
     *       man kommt ueberall heraus, ohne abzubauen oder zu bauen (0.67.3)</li>
     *   <li>wer noch im Bereich steht, wird vorher an den Rand gesetzt (0.67.3)</li>
     * </ul>
     * Gemerkt (Testkampf/Niederlage stellen wieder her), bleibt zerstoerbar.
     */
    void rubblePile(Location c, double rIn, double rOut, double rRegion, int maxH, int shown, int delay) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        // herabregnende Brocken, kommen zum Zeitpunkt des Setzens unten an
        for (int i = 0; i < shown; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = rIn + r.nextDouble() * (rOut - rIn);
            Location at = new Location(this.world, Math.floor(c.getX() + Math.cos(a) * d), this.floor + 30 + r.nextInt(25),
                    Math.floor(c.getZ() + Math.sin(a) * d));
            BlockData data = PILE_FULL[r.nextInt(PILE_FULL.length)].createBlockData();
            int start = Math.max(2, delay - 26 + r.nextInt(8));
            int ticks = Math.max(6, delay - start - r.nextInt(4));
            float drop = (float) (at.getY() - this.floor - 0.5);
            float spin = (float) ((r.nextDouble() - 0.5) * 2.5);
            float size = 0.6f + r.nextFloat() * 1.0f;
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                BlockDisplay disp = this.world.spawn(at, BlockDisplay.class, e -> {
                    e.setPersistent(false);
                    e.setBlock(data);
                    e.setViewRange(3.0f);
                    e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(size), new AxisAngle4f()));
                });
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (!disp.isValid()) return;
                    disp.setInterpolationDelay(0);
                    disp.setInterpolationDuration(ticks);
                    disp.setTransformation(new Transformation(new Vector3f(0, -drop, 0), new AxisAngle4f(spin, 1, 0, 1),
                            new Vector3f(size), new AxisAngle4f()));
                }, 2L);
                Bukkit.getScheduler().runTaskLater(this.plugin, disp::remove, ticks + 3L);
            }, start);
        }
        int gen = this.generation;
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (gen == this.generation) placePile(c, rIn, rOut, rRegion, maxH, false);
        }, delay);
        // spaeter nachstuerzende Teile (Statik) koennen neue Mulden machen: nochmals nur auffuellen
        for (long later : new long[]{40, 100, 160, 240, 340, 480}) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (gen == this.generation) placePile(c, rIn, rOut, rRegion, maxH, true);
            }, delay + later);
        }
    }

    /** 0.67.4: Zaehler der Wiederherstellungen – geplante Schuttschritte nach einer Reparatur verfallen. */
    private int generation;

    private void placePile(Location c, double rIn, double rOut, double rRegion, int maxH, boolean fillOnly) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int cx = c.getBlockX(), cz = c.getBlockZ(), ri = (int) Math.ceil(rRegion) + 1, n = 2 * ri + 1;
        final int WALL = Integer.MIN_VALUE, OUT = Integer.MIN_VALUE + 1;
        int[][] fixed = new int[n][n];      // Untergrenze: liegendes Geroell (darf nicht weg)
        int[][] h = new int[n][n];
        boolean[][] free = new boolean[n][n];
        int cap = maxH + 2;
        // 1. Spieler an den Rand setzen
        if (!fillOnly) evacuate(c, rIn - 0.5, rRegion, maxH);
        // 2. Spalten erfassen, Deko zerstoeren
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = cx - ri + i, z = cz - ri + j;
                double d = Math.sqrt(sq(x + 0.5 - c.getX()) + sq(z + 0.5 - c.getZ()));
                if (d > rRegion || !CathedralPlan.inArena(x, z) || z >= CathedralBuilder.LOFT_Z0 - 2) {
                    h[i][j] = OUT;
                    continue;
                }
                // Wand/Saeule (hoeher als der Haufen je wird): bleibt, zaehlt nicht
                int solid = 0;
                for (int dy = 0; dy <= cap + 1; dy++) {
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (b.isPassable()) break;
                    solid++;
                }
                if (solid > cap) {
                    h[i][j] = WALL;
                    continue;
                }
                for (int dy = 0; dy <= cap && !fillOnly; dy++) {             // 0.67.4: Nachfuellen zerstoert nichts
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (b.getType().isAir() || b.isLiquid()) continue;
                    if (this.rubble.contains(key(x, b.getY(), z))) continue;
                    forceBreak(b);                                              // Baenke, Teppiche, Kerzen, Deko
                }
                settle(x, z, cap);                                              // 0.67.5: Geroell faellt bis zum Boden
                int lying = 0;                                                  // Geroell vom Rand, von unten durchgehend
                for (int dy = 0; dy <= cap; dy++) {
                    if (this.world.getBlockAt(x, this.floor + dy, z).isPassable()) break;
                    lying++;
                }
                fixed[i][j] = lying;
                free[i][j] = d < rIn;
                int want = 0;
                if (fillOnly) {
                    // nur Mulden fuellen (unten)
                } else if (!free[i][j] && d <= rOut) {
                    double f = (d - rIn) / Math.max(1, rOut - rIn);           // 0 innen .. 1 aussen
                    double profile = f < 0.4 ? f / 0.4 : 1 - (f - 0.4) / 0.6;     // Kamm bei 40 %
                    want = (int) Math.round(maxH * profile * (0.75 + r.nextDouble() * 0.5) + r.nextDouble() * 0.6);
                } else if (!free[i][j] && r.nextDouble() < 0.15) {
                    want = 1;                                                 // vereinzelte Brocken aussen
                }
                h[i][j] = Math.max(lying, Math.min(want, maxH));
            }
        }
        // 3. abflachen: kein Nachbar mehr als 1 hoeher (von innen frei und aussen Boden her), liegendes bleibt
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int pass = 0; pass < 2 * n; pass++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (h[i][j] <= OUT) continue;
                    int lim = free[i][j] ? Math.max(fixed[i][j], 0) : Integer.MAX_VALUE;
                    for (int[] dd : D) {
                        int a = i + dd[0], b = j + dd[1];
                        int nb = (a < 0 || b < 0 || a >= n || b >= n || h[a][b] == OUT) ? 0 : h[a][b];
                        if (nb == WALL) continue;
                        lim = Math.min(lim, nb + 1);
                    }
                    int v = Math.max(fixed[i][j], Math.min(h[i][j], lim));
                    if (v != h[i][j]) {
                        h[i][j] = v;
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }
        // 4. Mulden auffuellen: jede Spalte hoechstens 1 unter ihrem hoechsten Nachbarn (man kommt immer heraus)
        for (int pass = 0; pass < 2 * n; pass++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (h[i][j] <= OUT || free[i][j]) continue;
                    int top = 0;
                    for (int[] dd : D) {
                        int a = i + dd[0], b = j + dd[1];
                        if (a < 0 || b < 0 || a >= n || b >= n) continue;
                        if (h[a][b] == WALL || h[a][b] == OUT) continue;
                        top = Math.max(top, h[a][b]);
                    }
                    if (h[i][j] < top - 1) {
                        h[i][j] = Math.min(cap, top - 1);
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }
        // 5. setzen
        int placed = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (h[i][j] <= OUT || h[i][j] <= fixed[i][j]) continue;
                int x = cx - ri + i, z = cz - ri + j;
                for (int dy = fixed[i][j]; dy < h[i][j]; dy++) {
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (!b.getType().isAir() && !b.isPassable()) continue;
                    if (occupied(b)) break;
                    boolean top = dy == h[i][j] - 1;
                    long k = key(x, b.getY(), z);
                    this.saved.putIfAbsent(k, b.getState());
                    Material m;
                    // 0.67.5: Platte obendrauf nur, wo kein Nachbar hoeher ist (sonst waere die Stufe 1,5 Bloecke hoch)
                    if (top && r.nextDouble() < 0.45 && !higherNeighbour(h, i, j, OUT, WALL)) m = PILE_TOP[r.nextInt(PILE_TOP.length)];
                    else if (r.nextDouble() < 0.02) m = Material.GOLD_BLOCK;              // vergoldete Reste
                    else m = PILE_FULL[r.nextInt(PILE_FULL.length)];
                    BlockData data = m.createBlockData();
                    if (data instanceof org.bukkit.block.data.Directional dir) {
                        org.bukkit.block.BlockFace[] f = {org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
                                org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST};
                        dir.setFacing(f[r.nextInt(4)]);
                    }
                    if (data instanceof org.bukkit.block.data.type.Slab slab) slab.setType(org.bukkit.block.data.type.Slab.Type.BOTTOM);
                    b.setBlockData(data, false);
                    this.rubble.add(k);
                    placed++;
                }
            }
        }
        if (fillOnly) return;
        Location at = new Location(this.world, c.getX(), this.floor + 1, c.getZ());
        this.world.playSound(at, "minecraft:block.stone.fall", SoundCategory.BLOCKS, 4.0f, 0.5f);
        this.world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 3.0f, 0.5f);
        this.world.playSound(at, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 4.0f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, at, Math.min(400, placed), rOut * 0.6, 0.6, rOut * 0.6, 0,
                Material.CALCITE.createBlockData());
        this.world.spawnParticle(Particle.POOF, at, 120, rOut * 0.6, 0.8, rOut * 0.6, 0.03);
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at, 40, rOut * 0.5, 0.5, rOut * 0.5, 0.02);
    }

    /** Wer im Bereich des Haufens steht, wird nach aussen an den Rand gesetzt (freier Platz am Boden, 2 Bloecke Luft). */
    private void evacuate(Location c, double rFrom, double rRegion, int maxH) {
        for (Player p : this.world.getPlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) continue;
            Location l = p.getLocation();
            double dx = l.getX() - c.getX(), dz = l.getZ() - c.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < rFrom || d > rRegion + 0.5 || l.getY() > this.floor + maxH + 4) continue;
            double base = d < 0.01 ? 0 : Math.atan2(dz, dx);
            Location to = null;
            outer:
            for (double out = rRegion + 2; out <= rRegion + 10; out += 2) {
                for (int k = 0; k < 16; k++) {
                    double a = base + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * Math.PI / 8;
                    int x = (int) Math.floor(c.getX() + Math.cos(a) * out), z = (int) Math.floor(c.getZ() + Math.sin(a) * out);
                    if (!CathedralPlan.inArena(x, z)) continue;
                    Block feet = this.world.getBlockAt(x, this.floor, z);
                    if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable()
                            && !this.world.getBlockAt(x, this.floor - 1, z).isPassable()) {
                        to = new Location(this.world, x + 0.5, this.floor, z + 0.5, l.getYaw(), l.getPitch());
                        break outer;
                    }
                }
            }
            if (to == null) continue;
            p.teleport(to);
            p.setFallDistance(0f);
            this.world.spawnParticle(Particle.END_ROD, to.clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.03);
        }
    }

    /** Steht da gerade jemand (Spieler, Engel, Boss)? Dann dort kein Geroell (sonst erstickt er). */
    private boolean occupied(Block b) {
        BoundingBox box = BoundingBox.of(b);
        for (org.bukkit.entity.Entity e : this.world.getNearbyEntities(box)) {
            if (e instanceof LivingEntity && e.getBoundingBox().overlaps(box)) return true;
        }
        return false;
    }

    /**
     * Testbefehl /fr boss einsturz: bricht die Saeulenreihe unter dem Seitenbalkon (Querhaus-Plattform) auf der Seite
     * {@code east} bzw. Reihe {@code north}; danach stuerzt ein, was keine Stuetze mehr hat.
     */
    public int testCollapse(boolean east, boolean north) {
        int n = 0;
        int z0 = north ? -19 : -11, z1 = north ? -17 : -9;
        for (int ax = 20; ax <= 42; ax++) {
            int x = east ? ax : -ax;
            for (int z = z0; z <= z1; z++) {
                for (int dy = 0; dy <= 12; dy++) {
                    Block b = this.world.getBlockAt(x, this.floor + dy, z);
                    if (b.getType().isSolid() && breakBlock(b, dy % 3 == 0)) n++;
                }
            }
        }
        if (n > 0) crumbleSound(new Location(this.world, east ? 31 : -31, this.floor + 4, (z0 + z1) / 2.0), n);
        return n;
    }

    /** Fuer Testbefehle: wie viele Bloecke im Modell, wie viel Geroell. */
    public String staticsInfo() {
        return this.model == null ? "Statik noch nicht gelesen" : "Statik " + this.model.size() + " Bloecke, Geroell " + this.rubble.size();
    }

    // =====================================================================
    // Wackeln (Kreuze, Sturzflug)
    // =====================================================================

    /** Die Bodensteine um {@code c} wackeln kurz (Kopien als Block-Displays, die zittern). */
    void wobble(Location c, double radius, double strength) {
        if (radius <= 0) return;
        int fy = this.floor - 1, ri = (int) Math.ceil(radius);
        List<BlockDisplay> list = new ArrayList<>();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int x = c.getBlockX() - ri; x <= c.getBlockX() + ri; x++) {
            for (int z = c.getBlockZ() - ri; z <= c.getBlockZ() + ri; z++) {
                double d = Math.sqrt(sq(x + 0.5 - c.getX()) + sq(z + 0.5 - c.getZ()));
                if (d > radius) continue;
                Block b = this.world.getBlockAt(x, fy, z);
                if (b.getType().isAir() || !b.getType().isSolid()) continue;
                if (!this.world.getBlockAt(x, fy + 1, z).isPassable()) continue;
                BlockData data = b.getBlockData();
                float amp = (float) (strength * (1.0 - d / (radius + 0.5)));
                Location at = b.getLocation();
                BlockDisplay disp = this.world.spawn(at, BlockDisplay.class, e -> {
                    e.setPersistent(false);
                    e.setBlock(data);
                    e.setViewRange(1.5f);
                    e.setTransformation(new Transformation(new Vector3f(-0.005f, 0.001f, -0.005f), new AxisAngle4f(),
                            new Vector3f(1.01f), new AxisAngle4f()));
                });
                list.add(disp);
                float phase = r.nextFloat();
                for (int step = 1; step <= 4; step++) {
                    final int s = step;
                    Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                        if (!disp.isValid()) return;
                        float up = s == 4 ? 0.001f : amp * (s % 2 == 1 ? 1f : 0.35f) * (1f - s * 0.18f);
                        float tilt = s == 4 ? 0f : (phase - 0.5f) * amp * 0.5f * (s % 2 == 1 ? 1 : -1);
                        disp.setInterpolationDelay(0);
                        disp.setInterpolationDuration(3);
                        disp.setTransformation(new Transformation(new Vector3f(-0.005f, up, -0.005f),
                                new AxisAngle4f(tilt, 1, 0, 0), new Vector3f(1.01f), new AxisAngle4f()));
                    }, 1L + (step - 1) * 3L + (long) (d * 1.5));
                }
            }
        }
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> list.forEach(BlockDisplay::remove), 18L + (long) radius * 2);
        this.world.playSound(c, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 1.6f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, c.clone().add(0, 0.2, 0), (int) (12 * radius), radius * 0.6, 0.1, radius * 0.6, 0,
                this.world.getBlockAt(c.getBlockX(), fy, c.getBlockZ()).getBlockData());
    }

    // =====================================================================
    // Wiederherstellen
    // =====================================================================

    /** Alles zurueck (Niederlage, Abschalten). */
    public int restore() {
        this.generation++;
        int n = 0;
        List<BlockState> list = new ArrayList<>(this.saved.values());
        // erst die festen Bloecke, dann Anbauten (sonst fallen Laternen und Teppiche ab)
        list.sort((a, b) -> Boolean.compare(!a.getType().isSolid(), !b.getType().isSolid()));
        for (BlockState s : list) {
            if (s.update(true, false)) n++;
        }
        this.saved.clear();
        resetStatics();
        return n;
    }

    /** Nach einem Sieg: Schaeden bleiben, nur das Gedaechtnis vergessen. */
    void forget() {
        this.saved.clear();
        resetStatics();
    }

    private static double sq(double v) {
        return v * v;
    }
}
