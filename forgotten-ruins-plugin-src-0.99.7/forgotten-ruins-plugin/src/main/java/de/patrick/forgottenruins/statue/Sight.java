package de.patrick.forgottenruins.statue;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Sieht ein Spieler die Statue? Sichtfeld, Waende und Dunkelheit, wie in der Mod. */
public final class Sight {

    /** 0.5 = 60 Grad zu jeder Seite. Kleiner = breiteres Sichtfeld. */
    public static final double VIEW_COS = 0.5;
    public static final double VIEW_RANGE = 128.0;
    /** Bis zu dieser Lichtstufe gilt es als voellig dunkel: dann sieht man die Statue nur mit Nachtsicht. */
    public static final int DARK_LIGHT_LEVEL = 1;

    private Sight() {}

    public static boolean isInDarkness(Entity statue) {
        return isInDarkness(statue.getWorld(), statue.getBoundingBox());
    }

    public static boolean isInDarkness(World w, BoundingBox box) {
        Vector c = box.getCenter();
        int feet = w.getBlockAt(c.getBlockX(), (int) Math.floor(box.getMinY() + 0.2), c.getBlockZ()).getLightLevel();
        int eyes = w.getBlockAt(c.getBlockX(), (int) Math.floor(box.getMaxY() - 0.3), c.getBlockZ()).getLightLevel();
        return Math.max(feet, eyes) <= DARK_LIGHT_LEVEL;
    }

    /** Zuschauer und Tote sehen nichts; Kreativspieler zaehlen als Beobachter (praktisch zum Testen). */
    public static boolean canObserve(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR && !p.isDead();
    }

    public static boolean canSee(Player p, Entity statue, boolean dark) {
        return canSee(p, statue.getWorld(), statue.getBoundingBox(), dark);
    }

    /** Sieht irgendein Spieler (mit offenen Augen) diesen Bereich? Fuer Teleport-Ziele. */
    public static boolean isObserved(World w, BoundingBox box, BlinkTracker blinks) {
        boolean dark = isInDarkness(w, box);
        for (Player p : w.getPlayers()) {
            if (blinks != null && blinks.isBlinking(p)) continue;
            if (canSee(p, w, box, dark)) return true;
        }
        return false;
    }

    public static boolean canSee(Player p, World world, BoundingBox box, boolean dark) {
        if (!canObserve(p) || p.getWorld() != world) return false;
        if (dark && !p.hasPotionEffect(PotionEffectType.NIGHT_VISION)) return false;
        Vector eye = p.getEyeLocation().toVector();
        Vector c = box.getCenter();
        if (eye.distanceSquared(c) > VIEW_RANGE * VIEW_RANGE) return false;
        Vector look = p.getEyeLocation().getDirection();
        Vector[] points = {
                c,
                new Vector(c.getX(), box.getMaxY() - 0.2, c.getZ()),
                new Vector(c.getX(), box.getMinY() + 0.3, c.getZ()),
                new Vector(box.getMinX(), c.getY(), box.getMinZ()), new Vector(box.getMaxX(), c.getY(), box.getMaxZ()),
                new Vector(box.getMinX(), c.getY(), box.getMaxZ()), new Vector(box.getMaxX(), c.getY(), box.getMinZ())
        };
        for (Vector pt : points) {
            Vector to = pt.clone().subtract(eye);
            double len = to.length();
            if (len < 0.5) return true;
            if (to.dot(look) / len < VIEW_COS) continue;
            RayTraceResult hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), to.normalize(), len,
                    FluidCollisionMode.NEVER, true);
            if (hit == null || hit.getHitBlock() == null) return true;
        }
        return false;
    }
}
