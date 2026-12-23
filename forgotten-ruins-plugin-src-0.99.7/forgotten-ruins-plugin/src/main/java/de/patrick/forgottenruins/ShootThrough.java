package de.patrick.forgottenruins;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

/**
 * 0.59.3: Die eigenen Bruestungsmauern der Kathedrale (Goldmauer = Harzziegelmauer, Quarzmauer = Schlammziegelmauer)
 * halten Spieler auf, aber keine Geschosse: Pfeile, Dreizacke und andere Geschosse fliegen hindurch, die Lichtbaelle
 * der Diener ebenso, und die Sicht der Diener geht hindurch.
 */
public final class ShootThrough implements Listener {

    /** Durch diese Bloecke wird hindurchgeschossen. */
    public static boolean passes(Block b) {
        Material m = b.getType();
        return m == Material.RESIN_BRICK_WALL || m == Material.MUD_BRICK_WALL;
    }

    /** Fuer Raytraces: kollidiert der Strahl mit diesem Block? */
    public static boolean collides(Block b) {
        return !passes(b);
    }

    /** Freie Sicht von Auge zu Auge, die Bruestungsmauern zaehlen nicht. */
    public static boolean sees(LivingEntity from, LivingEntity to) {
        if (from.getWorld() != to.getWorld()) return false;
        Location a = from.getEyeLocation(), b = to.getEyeLocation();
        Vector dir = b.toVector().subtract(a.toVector());
        double len = dir.length();
        if (len < 1.0E-3) return true;
        if (len > 128) return false;
        return a.getWorld().rayTraceBlocks(a, dir.normalize(), len, FluidCollisionMode.NEVER, true, ShootThrough::collides) == null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHit(ProjectileHitEvent e) {
        if (e.getHitBlock() != null && e.getHitEntity() == null && passes(e.getHitBlock())) e.setCancelled(true);
    }
}
