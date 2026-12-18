package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.dimension.ColosseumBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * SH16 (0.53): echte Magma-Risse in Satans Arena, wie beim Bodenstampfer des Behemoth. Ein Riss waechst Block fuer
 * Block, wer auf einem frisch aufreissenden Block steht, nimmt Schaden und brennt; nach
 * {@code bosses.satan.attacks.crack-seconds} wird jeder Block wieder zum alten Boden.
 * <p>
 * Formen: gerade Linie (Schlag von oben), Halbkreis (Seitenschlag), Stern mit Krater (Drop). Nur volle, feste
 * Bodenbloecke mit freiem Raum darueber, in der Arena und nicht an den Stufen des Lavalochs.
 */
final class SatanCracks {

    private record Crack(BlockData old, long restoreAt) {
    }

    private record Pending(Block block, long at) {
    }

    private final World world;
    private final int floor;
    private final Predicate<Location> inArena;
    private final Consumer<Location> onOpen;
    private final Map<Block, Crack> cracks = new LinkedHashMap<>();
    private final List<Pending> pending = new ArrayList<>();

    /**
     * @param floor  Hoehe des Arenabodens (Fuesse)
     * @param onOpen wird mit der Oberseite jedes frisch aufreissenden Blocks aufgerufen (Schaden)
     */
    SatanCracks(World world, int floor, Predicate<Location> inArena, Consumer<Location> onOpen) {
        this.world = world;
        this.floor = floor;
        this.inArena = inArena;
        this.onOpen = onOpen;
    }

    // =====================================================================
    // Formen
    // =====================================================================

    /** Gerader Riss ab {@code from} in Richtung {@code dir}, {@code length} Bloecke, leicht geschlaengelt. */
    void line(Location from, Vector dir, int length, int delay) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector d = dir.clone().setY(0);
        if (d.lengthSquared() < 1e-4) return;
        d.normalize();
        Vector side = new Vector(-d.getZ(), 0, d.getX());
        double wiggle = 0;
        Set<Block> planned = new HashSet<>();
        long now = this.world.getGameTime();
        for (int step = 0; step <= length; step++) {
            wiggle = Math.max(-0.9, Math.min(0.9, wiggle + r.nextDouble(-0.35, 0.35)));
            double x = from.getX() + d.getX() * step + side.getX() * wiggle;
            double z = from.getZ() + d.getZ() * step + side.getZ() * wiggle;
            plan(x, z, now + delay + step, planned);
            if (step < length / 2 && r.nextFloat() < 0.45f) {              // vorn breiter, zur Spitze hin schmal
                plan(x + side.getX() * (r.nextBoolean() ? 1 : -1), z + side.getZ() * (r.nextBoolean() ? 1 : -1),
                        now + delay + step + 1, planned);
            }
        }
    }

    /**
     * Halbkreis um {@code center} mit Radius {@code radius}: von links ({@code left}) ueber vorn ({@code forward})
     * nach rechts, waechst in dieser Reihenfolge ueber {@code growTicks}.
     */
    void arc(Location center, double radius, Vector forward, Vector left, int delay, int growTicks) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Set<Block> planned = new HashSet<>();
        long now = this.world.getGameTime();
        int steps = (int) Math.ceil(Math.PI * radius * 1.4);
        for (int i = 0; i <= steps; i++) {
            double th = Math.PI / 2 - Math.PI * i / steps;                // +90 (links) ueber 0 (vorn) bis -90 (rechts)
            double rr = radius + r.nextDouble(-0.3, 0.3);
            double x = center.getX() + (forward.getX() * Math.cos(th) + left.getX() * Math.sin(th)) * rr;
            double z = center.getZ() + (forward.getZ() * Math.cos(th) + left.getZ() * Math.sin(th)) * rr;
            long at = now + delay + Math.round((double) growTicks * i / steps);
            plan(x, z, at, planned);
            if (r.nextFloat() < 0.35f) {                                  // hier und da eine Ader nach aussen
                plan(x + (x - center.getX()) / rr, z + (z - center.getZ()) / rr, at + 1, planned);
            }
        }
    }

    /** Stern aus {@code rays} Rissen ab {@code c}, dazu ein Krater (Scheibe) mit {@code crater} Bloecken Radius. */
    void star(Location c, int rays, int length, double crater) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Set<Block> planned = new HashSet<>();
        long now = this.world.getGameTime();
        int cr = (int) Math.ceil(crater);
        for (int dx = -cr; dx <= cr; dx++) {
            for (int dz = -cr; dz <= cr; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > crater + r.nextDouble(-0.4, 0.3)) continue;
                plan(c.getX() + dx, c.getZ() + dz, now + Math.round(d), planned);
            }
        }
        double base = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < Math.max(1, rays); i++) {
            double a = base + i * 2 * Math.PI / rays + r.nextDouble(-0.25, 0.25);
            double side = 0;
            for (int step = (int) crater; step <= length; step++) {
                side = Math.max(-1.2, Math.min(1.2, side + r.nextDouble(-0.45, 0.45)));
                double px = c.getX() + Math.cos(a) * step - Math.sin(a) * side;
                double pz = c.getZ() + Math.sin(a) * step + Math.cos(a) * side;
                plan(px, pz, now + 1 + step, planned);
            }
        }
    }

    private void plan(double x, double z, long at, Set<Block> planned) {
        Block b = floorNear(x, z);
        if (b == null || !planned.add(b)) return;
        this.pending.add(new Pending(b, at));
    }

    /** Bodenblock an (x, z): zwei ueber bis drei unter dem Arenaboden, mit freiem Raum darueber. */
    private Block floorNear(double x, double z) {
        for (int dy = 1; dy >= -3; dy--) {
            Block b = this.world.getBlockAt((int) Math.floor(x), this.floor - 1 + dy, (int) Math.floor(z));
            if (eligible(b)) return b;
        }
        return null;
    }

    private boolean eligible(Block b) {
        if (this.cracks.containsKey(b)) return false;
        Material m = b.getType();
        if (!m.isSolid() || !m.isOccluding() || m == Material.MAGMA_BLOCK || m == Material.BEDROCK) return false;
        if (b.getState() instanceof TileState) return false;
        Block above = b.getRelative(0, 1, 0);
        if (!above.isPassable() || above.isLiquid()) return false;
        if (nearPit(b.getX(), b.getZ())) return false;                     // Stufen am Lavaloch bleiben, wie sie sind
        return this.inArena.test(above.getLocation().add(0.5, 0.1, 0.5));
    }

    /** Lavaloch samt Stufen (Kolosseum liegt bei 0/0). */
    static boolean nearPit(double x, double z) {
        double a = ColosseumBuilder.PIT_A + 4.2, b = ColosseumBuilder.PIT_B + 4.2;
        return (x / a) * (x / a) + (z / b) * (z / b) < 1;
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    /** Jeden Tick: Risse wachsen lassen und zuruecksetzen. */
    void tick() {
        if (this.pending.isEmpty() && this.cracks.isEmpty()) return;
        long now = this.world.getGameTime();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int keep = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.attacks.crack-seconds", 6);
        for (Iterator<Pending> it = this.pending.iterator(); it.hasNext(); ) {
            Pending pc = it.next();
            if (pc.at() > now) continue;
            it.remove();
            Block b = pc.block();
            if (!eligible(b)) continue;
            this.cracks.put(b, new Crack(b.getBlockData(), now + keep + r.nextInt(0, 30)));
            b.setType(Material.MAGMA_BLOCK, false);
            Location top = b.getLocation().add(0.5, 1.05, 0.5);
            this.world.spawnParticle(Particle.LAVA, top, 2, 0.25, 0.05, 0.25, 0);
            this.world.spawnParticle(Particle.FLAME, top, 3, 0.3, 0.05, 0.3, 0.01);
            this.world.spawnParticle(Particle.BLOCK, top, 6, 0.3, 0.05, 0.3, 0, Material.BLACKSTONE.createBlockData());
            if (r.nextFloat() < 0.25f) this.world.playSound(top, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
            this.onOpen.accept(top);
        }
        for (Iterator<Map.Entry<Block, Crack>> it = this.cracks.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, Crack> e = it.next();
            if (e.getValue().restoreAt() > now) {
                if (r.nextFloat() < 0.04f) {
                    this.world.spawnParticle(Particle.SMOKE, e.getKey().getLocation().add(0.5, 1.05, 0.5), 1, 0.2, 0, 0.2, 0.01);
                }
                continue;
            }
            restore(e.getKey(), e.getValue());
            it.remove();
        }
    }

    private void restore(Block b, Crack c) {
        if (b.getType() == Material.MAGMA_BLOCK) b.setBlockData(c.old(), false);
        this.world.spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 3, 0.25, 0.05, 0.25, 0.01);
    }

    /** Alles sofort zurueck (Sieg, Niederlage, Abschalten). */
    void restoreAll() {
        this.pending.clear();
        for (Map.Entry<Block, Crack> e : this.cracks.entrySet()) restore(e.getKey(), e.getValue());
        this.cracks.clear();
    }
}
