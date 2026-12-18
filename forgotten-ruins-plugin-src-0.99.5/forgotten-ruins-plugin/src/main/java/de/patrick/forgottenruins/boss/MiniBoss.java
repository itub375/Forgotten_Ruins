package de.patrick.forgottenruins.boss;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * Mini-Boss eines Klosters (Roadmap MB1, 0.39): Michael in der Oberwelt, Behemoth im Nether. Den Ablauf (Erwachen auf
 * der Treppe, Gitter, Niederlage mit Reset, Sieg) steuert der Ort; der Boss kuemmert sich um Bewegung und Angriffe.
 * Beide sind nur unter dem Trank des Zerfalls verwundbar.
 */
public interface MiniBoss {

    /** Was der Kampf vom Ort braucht. */
    interface Arena {
        /** In der Halle (mit Empore)? */
        boolean inHall(Location l);

        /** Kaempfer: Spieler im Ueberlebens- oder Abenteuermodus, lebend, in der Halle. */
        List<Player> fighters();

        /** Wo der Boss steht, wenn er ruht (Fuesse auf dem Sockel). */
        Location home();

        /** Block waehrend des Kampfes vor Abbau schuetzen bzw. freigeben (Magma-Risse des Behemoth). */
        default void protect(Block b, boolean on) {
        }
    }

    enum Hit { IMMUNE, BLOCKED, DAMAGE }

    void tick();

    LivingEntity body();

    boolean isBody(UUID id);

    /** Ein Spieler trifft den Boss; {@code source}: Spieler bzw. Geschoss (fuer die Richtung). */
    Hit onHit(Location source);

    /** Wurftrank des Zerfalls in der Naehe gelandet? Dann wird er verwundbar. */
    boolean splash(Location hit, int ticks);

    boolean isDecayed();

    /** Angriff, der gerade laeuft (fuer die Statusanzeige), sonst null. */
    String currentAttack();

    /** Sieg: zerfaellt mit Effekt. Die Figur entfernt der Ort. */
    void die();

    /** Still entfernen (Scheitern, Abschalten); veraenderte Bloecke kommen zurueck. */
    void remove();

    /** Fuer Tests: diesen Angriff sofort beginnen. */
    boolean force(String name);

    /** Fuer Tests: verwundbar machen, als haette ein Trank getroffen. */
    void decay(int ticks);
}
