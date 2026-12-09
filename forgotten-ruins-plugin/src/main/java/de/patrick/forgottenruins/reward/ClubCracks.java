package de.patrick.forgottenruins.reward;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Keule des Satans (0.58.2): Magma-Risse wie im Bosskampf (boss/SatanCracks), aber im freien Gelaende. Ein Riss
 * waechst Block fuer Block und folgt dem Boden (eine Stufe hoch, drei hinunter); wer auf einem frisch aufreissenden
 * Block steht, nimmt Schaden und brennt. Nach {@code items.rewards.sword.crack-seconds} wird jeder Block wieder zum
 * alten Boden; beim Abschalten des Plugins sofort.
 * <p>
 * Nie angefasst: Bloecke mit Inhalt (Truhen, Spawner, Schilder ...), Grundgestein, Obsidian (Portalrahmen), Endportal-
 * rahmen, Bloecke unter Tueren, Portalen oder Fluessigkeit, Bloecke, die schon Magma sind.
 */
final class ClubCracks {

    private record Crack(BlockData old, long restoreAt, UUID owner) {
    }

    private record Pending(Block block, long at, UUID owner) {
    }

    /** Wer gerade auf eigenem Magma steht, nimmt keinen Schaden davon. */
    interface OnOpen {
        void open(Location top, UUID owner);
    }

    private final OnOpen onOpen;
    private final Map<Block, Crack> cracks = new LinkedHashMap<>();
    private final List<Pending> pending = new ArrayList<>();

    ClubCracks(OnOpen onOpen) {
        this.onOpen = onOpen;
    }

    // =====================================================================
    // Formen
    // =====================================================================

    /** Gerader Riss ab {@code from} in Richtung {@code dir}, {@code length} Bloecke, leicht geschlaengelt. */
    void line(Player owner, Location from, Vector dir, int length, int startDelay) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector d = dir.clone().setY(0);
        if (d.lengthSquared() < 1e-4) return;
        d.normalize();
        Vector side = new Vector(-d.getZ(), 0, d.getX());
        World w = from.getWorld();
        long now = w.getGameTime();
        double wiggle = 0;
        int y = from.getBlockY();
        Set<Block> planned = new HashSet<>();
        for (int step = 0; step <= length; step++) {
            wiggle = Math.max(-0.8, Math.min(0.8, wiggle + r.nextDouble(-0.3, 0.3)));
            double x = from.getX() + d.getX() * step + side.getX() * wiggle;
            double z = from.getZ() + d.getZ() * step + side.getZ() * wiggle;
            Block b = groundNear(w, x, y, z);
            if (b == null) {
                if (step > 1) break;                                       // Wand oder Abgrund: hier endet der Riss
                continue;
            }
            y = b.getY() + 1;                                              // dem Boden folgen
            plan(b, now + startDelay + step, owner, planned);
            if (step < length / 2 && r.nextFloat() < 0.4f) {               // vorn breiter, zur Spitze hin schmal
                Block n = groundNear(w, x + side.getX() * (r.nextBoolean() ? 1 : -1), y, z + side.getZ() * (r.nextBoolean() ? 1 : -1));
                if (n != null) plan(n, now + startDelay + step + 1, owner, planned);
            }
        }
    }

    /** Stern aus {@code rays} Rissen ab {@code c}, gleichmaessig verteilt (erster in Blickrichtung), dazu ein Krater. */
    void star(Player owner, Location c, Vector forward, int rays, int length, double crater) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = c.getWorld();
        long now = w.getGameTime();
        Set<Block> planned = new HashSet<>();
        int cr = (int) Math.ceil(crater);
        for (int dx = -cr; dx <= cr; dx++) {
            for (int dz = -cr; dz <= cr; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > crater + r.nextDouble(-0.4, 0.3)) continue;
                Block b = groundNear(w, c.getX() + dx, c.getBlockY(), c.getZ() + dz);
                if (b != null) plan(b, now + Math.round(dist), owner, planned);
            }
        }
        double base = Math.atan2(forward.getZ(), forward.getX());
        for (int i = 0; i < Math.max(1, rays); i++) {
            double a = base + i * 2 * Math.PI / rays;
            line(owner, c.clone().add(Math.cos(a) * crater, 0, Math.sin(a) * crater), new Vector(Math.cos(a), 0, Math.sin(a)),
                    length, 1 + (int) crater);
        }
    }

    private void plan(Block b, long at, Player owner, Set<Block> planned) {
        if (!planned.add(b)) return;
        this.pending.add(new Pending(b, at, owner.getUniqueId()));
    }

    /** Bodenblock bei (x, z) in der Naehe der Fusshoehe y: eine Stufe hoch bis drei hinunter. */
    private Block groundNear(World w, double x, int y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
        for (int dy : new int[] {-1, 0, -2, -3, -4}) {
            Block b = w.getBlockAt(bx, y + dy, bz);
            if (eligible(b)) return b;
            if (dy == -1 && !b.isPassable()) {
                // Fuss steckt in einem Block: eine Stufe hoeher versuchen
                Block up = b.getRelative(0, 1, 0);
                if (eligible(up)) return up;
            }
        }
        return null;
    }

    private boolean eligible(Block b) {
        if (this.cracks.containsKey(b)) return false;
        Material m = b.getType();
        if (!m.isSolid() || !m.isOccluding() || m == Material.MAGMA_BLOCK) return false;
        if (m == Material.BEDROCK || m == Material.OBSIDIAN || m == Material.CRYING_OBSIDIAN || m == Material.END_PORTAL_FRAME
                || m == Material.REINFORCED_DEEPSLATE || m == Material.BARRIER || m == Material.SPAWNER) return false;
        if (b.getState() instanceof TileState) return false;
        Block above = b.getRelative(0, 1, 0);
        if (!above.isPassable() || above.isLiquid()) return false;
        Material am = above.getType();
        return !Tag.DOORS.isTagged(am) && am != Material.NETHER_PORTAL && am != Material.END_PORTAL;
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    /** Jeden Tick: Risse wachsen lassen und zuruecksetzen. */
    void tick(int keepTicks) {
        if (this.pending.isEmpty() && this.cracks.isEmpty()) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Iterator<Pending> it = this.pending.iterator(); it.hasNext(); ) {
            Pending pc = it.next();
            Block b = pc.block();
            World w = b.getWorld();
            if (pc.at() > w.getGameTime()) continue;
            it.remove();
            if (!w.isChunkLoaded(b.getX() >> 4, b.getZ() >> 4) || !eligible(b)) continue;
            this.cracks.put(b, new Crack(b.getBlockData(), w.getGameTime() + keepTicks + r.nextInt(0, 30), pc.owner()));
            b.setType(Material.MAGMA_BLOCK, false);
            Location top = b.getLocation().add(0.5, 1.05, 0.5);
            w.spawnParticle(Particle.LAVA, top, 2, 0.25, 0.05, 0.25, 0);
            w.spawnParticle(Particle.FLAME, top, 3, 0.3, 0.05, 0.3, 0.01);
            w.spawnParticle(Particle.BLOCK, top, 6, 0.3, 0.05, 0.3, 0, Material.BLACKSTONE.createBlockData());
            if (r.nextFloat() < 0.25f) w.playSound(top, "minecraft:block.basalt.break", SoundCategory.PLAYERS, 1.0f, 0.6f);
            this.onOpen.open(top, pc.owner());
        }
        for (Iterator<Map.Entry<Block, Crack>> it = this.cracks.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, Crack> e = it.next();
            Block b = e.getKey();
            if (e.getValue().restoreAt() > b.getWorld().getGameTime()) {
                if (r.nextFloat() < 0.04f) b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 1, 0.2, 0, 0.2, 0.01);
                continue;
            }
            restore(b, e.getValue());
            it.remove();
        }
    }

    /** Steht der Ort auf einem Magma-Riss dieses Spielers? (Er selbst verbrennt sich nicht daran.) */
    boolean ownedBy(Block b, UUID owner) {
        Crack c = this.cracks.get(b);
        return c != null && owner.equals(c.owner());
    }

    private static void restore(Block b, Crack c) {
        if (b.getType() == Material.MAGMA_BLOCK) b.setBlockData(c.old(), false);
        b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 3, 0.25, 0.05, 0.25, 0.01);
    }

    /** Alles sofort zurueck (Abschalten, /fr reload). */
    void restoreAll() {
        this.pending.clear();
        for (Map.Entry<Block, Crack> e : this.cracks.entrySet()) restore(e.getKey(), e.getValue());
        this.cracks.clear();
    }
}
