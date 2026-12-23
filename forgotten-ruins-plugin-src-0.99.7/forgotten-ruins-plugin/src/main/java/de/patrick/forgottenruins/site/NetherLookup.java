package de.patrick.forgottenruins.site;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * 0.36: Helfer fuer die Nether-Befehle (aus der alten Nether-Ortssuche bis 0.35 uebrig): welche Welt der Nether ist,
 * welche Nether-Stelle zu einem Spieler gehoert, und eine Ortszeile mit Hoehe und Klick zum Teleportieren.
 */
public final class NetherLookup {

    private NetherLookup() {
    }

    /** Erster Nether des Servers (ohne die Dimensionen des Plugins) oder null. */
    public static World netherWorld() {
        for (World w : Bukkit.getWorlds()) if (Realm.of(w) == Realm.NETHER) return w;
        return null;
    }

    /** Nether-Stelle x/z zu einer Position: im Nether dieselbe, aus der Oberwelt x/8, z/8, sonst null. */
    public static double[] netherOrigin(org.bukkit.Location from) {
        Realm r = Realm.of(from.getWorld());
        if (r == Realm.NETHER) return new double[] {from.getX(), from.getZ()};
        if (r == Realm.OVERWORLD) return new double[] {from.getX() / 8, from.getZ() / 8};
        return null;
    }

    /** Ortszeile: Standplatz mit Klick zum Teleportieren, Bodenhoehe, Herz, Entfernung. */
    public static Component line(Site s, org.bukkit.entity.Entity viewer) {
        World w = s.world();
        int[] at = standSpot(s);
        String coords = "[" + at[0] + ", " + at[1] + ", " + at[2] + "]";
        boolean here = viewer != null && viewer.getWorld() == w;
        String tp = here ? "/tp @s " + at[0] + " " + at[1] + " " + at[2]
                : "/execute in " + w.getKey().asString() + " run tp @s " + at[0] + " " + at[1] + " " + at[2];
        Component c = Component.text(coords, NamedTextColor.GREEN)
                .clickEvent(ClickEvent.suggestCommand(tp))
                .hoverEvent(HoverEvent.showText(Component.text("Klicken zum Teleportieren (Standplatz am Boden)")));
        Block h = s.heart();
        String dist = "";
        if (viewer != null) {
            double[] o = netherOrigin(viewer.getLocation());
            if (o != null) dist = ", " + Math.round(Math.hypot(at[0] - o[0], at[2] - o[1])) + " Blöcke entfernt"
                    + (here ? "" : " im Nether");
        }
        return c.append(Component.text(" (Boden y=" + (at[1] - 1) + ", Herz " + h.getX() + " " + h.getY() + " " + h.getZ() + dist + ")",
                NamedTextColor.GRAY));
    }

    /** Freier Standplatz nahe am Herz auf Bodenhoehe (Fuesse), sonst vor dem Ort. */
    static int[] standSpot(Site s) {
        World w = s.world();
        Layout l = s.layout();
        int floor = s.placement.y(l.intIn("terrain", "floor_y", 1) - 1);        // Block, auf dem man steht (0.41: kopfueber die Decke)
        int[] r = s.placement.rect();
        int fx = (r[0] + r[2]) / 2, fz = r[1] - 2;
        if (w == null) return new int[] {fx, floor + 1, fz};
        Block h = s.heart();
        if (w.isChunkLoaded(h.getX() >> 4, h.getZ() >> 4)) {
            int[] best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    int x = h.getX() + dx, z = h.getZ() + dz;
                    if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                    for (int y = floor; y <= floor + 4; y++) {
                        Block below = w.getBlockAt(x, y, z), feet = below.getRelative(0, 1, 0), head = below.getRelative(0, 2, 0);
                        Material bm = below.getType();
                        if (!bm.isSolid() || bm == Material.MAGMA_BLOCK || bm == Material.LAVA) continue;
                        if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) continue;
                        if (feet.getType() == Material.FIRE || feet.getType() == Material.SOUL_FIRE) continue;
                        double d = dx * dx + dz * dz + (y - floor) * 2;
                        if (d < bestD) { bestD = d; best = new int[] {x, y + 1, z}; }
                        break;
                    }
                }
            }
            if (best != null) return best;
        }
        return new int[] {fx, floor + 1, fz};
    }
}
