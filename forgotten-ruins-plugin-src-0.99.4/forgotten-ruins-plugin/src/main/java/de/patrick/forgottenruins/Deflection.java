package de.patrick.forgottenruins;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * BL10: Ring des Ophaniel lenkt auch die selbstgebauten Geschosse des Plugins ab (Lichtbaelle der Statuen und Diener,
 * Lavabrocken). Die Geschosse der Bosse fragen hier nicht nach. Jedes Geschoss fragt pro Flug nur so lange, bis es
 * einmal abgelenkt wurde.
 */
public final class Deflection {

    /** Liefert die neue Geschwindigkeit, wenn das Geschoss an dieser Stelle abgelenkt wird, sonst null. */
    public interface Handler {
        Vector deflect(Location pos, Vector velocity);
    }

    private static Handler handler;

    private Deflection() {
    }

    public static void setHandler(Handler h) {
        handler = h;
    }

    /** Geschwindigkeit nach einer Ablenkung, oder null (keine Ablenkung). */
    public static Vector check(Location pos, Vector velocity) {
        Handler h = handler;
        if (h == null || pos == null || velocity == null) return null;
        try {
            return h.deflect(pos, velocity);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Dreht {@code v} um {@code radians} von der Richtung {@code toTarget} weg (in der Ebene beider Vektoren).
     * Fliegt das Geschoss genau auf das Ziel zu, wird zu einer zufaelligen Seite gedreht.
     */
    public static Vector turnAway(Vector v, Vector toTarget, double radians) {
        Vector axis = v.clone().crossProduct(toTarget);
        if (axis.lengthSquared() < 1.0E-8) {
            axis = v.clone().crossProduct(new Vector(0, 1, 0));
            if (axis.lengthSquared() < 1.0E-8) axis = new Vector(1, 0, 0);
            if (Math.random() < 0.5) axis.multiply(-1);
        }
        return v.clone().rotateAroundNonUnitAxis(axis, -radians);
    }
}
