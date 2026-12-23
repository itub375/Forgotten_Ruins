package de.patrick.forgottenruins.dimension;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

import org.bukkit.Art;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.entity.Painting;

/**
 * 0.59.9: Was die Blockvorlagen nicht tragen koennen: Muster der Banner (Blockdaten) und Gemaelde (Objekte).
 * Quelle {@code cathedral/extras.txt}, aus der Testwelt gelesen. Zeilen:
 * {@code banner x dy z farbe:muster,...} und {@code painting x dy z blickrichtung motiv}; y = Boden + dy.
 * Der Bannerblock selbst kommt aus {@code vorlagen.txt}.
 */
final class CathedralExtras {

    private record Line(String kind, int x, int dy, int z, String[] rest) {}

    private static List<Line> lines;

    private CathedralExtras() {}

    private static synchronized List<Line> lines(Logger log) {
        if (lines != null) return lines;
        List<Line> out = new ArrayList<>();
        try (InputStream in = CathedralExtras.class.getResourceAsStream("/cathedral/extras.txt")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String s;
                while ((s = r.readLine()) != null) {
                    s = s.trim();
                    if (s.isEmpty() || s.startsWith("#")) continue;
                    String[] p = s.split("\\s+");
                    if (p.length < 5) continue;
                    String[] rest = new String[p.length - 4];
                    System.arraycopy(p, 4, rest, 0, rest.length);
                    out.add(new Line(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), rest));
                }
            }
        } catch (Exception e) {
            log.warning("cathedral/extras.txt nicht lesbar: " + e);
        }
        lines = out;
        return out;
    }

    /** Banner bemustern und Gemaelde aufhaengen (alte Gemaelde an derselben Stelle vorher entfernen). */
    static void apply(World w, int floor, Logger log) {
        int banners = 0, paintings = 0;
        for (Line l : lines(log)) {
            int y = floor + l.dy();
            try {
                if (l.kind().equals("banner")) {
                    BlockState st = w.getBlockAt(l.x(), y, l.z()).getState();
                    if (!(st instanceof Banner b)) continue;
                    List<Pattern> ps = new ArrayList<>();
                    for (String part : l.rest()[0].split(",")) {
                        String[] cp = part.split(":");
                        PatternType t = Registry.BANNER_PATTERN.get(NamespacedKey.minecraft(cp[1]));
                        if (t == null) continue;
                        ps.add(new Pattern(DyeColor.valueOf(cp[0].toUpperCase(Locale.ROOT)), t));
                    }
                    b.setPatterns(ps);
                    b.update(true, false);
                    banners++;
                } else if (l.kind().equals("painting")) {
                    BlockFace face = BlockFace.valueOf(l.rest()[0].toUpperCase(Locale.ROOT));
                    Art art = Registry.ART.get(NamespacedKey.minecraft(l.rest()[1]));
                    if (art == null) continue;
                    Location loc = new Location(w, l.x(), y, l.z());
                    for (Painting old : w.getNearbyEntitiesByType(Painting.class, loc.clone().add(0.5, 0.5, 0.5), 2.5)) {
                        old.remove();
                    }
                    w.spawn(loc, Painting.class, p -> {
                        p.setFacingDirection(face, true);
                        p.setArt(art, true);
                    });
                    paintings++;
                }
            } catch (RuntimeException e) {
                log.warning("Kathedrale: " + l.kind() + " bei " + l.x() + " " + y + " " + l.z() + " nicht gesetzt: " + e);
            }
        }
        log.info("Kathedrale: " + banners + " Banner bemustert, " + paintings + " Gemaelde aufgehaengt");
    }
}
