package de.patrick.forgottenruins.boss;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Ein Boss in der Arena (Phase 6.4 ff.). Den Ablauf (Phasen, Wellen, Scheitern, Sieg) steuert {@link BossFight};
 * der Boss kuemmert sich um Aussehen, Bewegung und Angriffe.
 * <ul>
 *   <li>{@link OphanielBoss} (6.5): Ringe voller Augen, schwebt und teleportiert sich, 7 Angriffe.</li>
 *   <li>{@link ServantBoss}: Platzhalter aus 6.4 (grosse Figur mit Diener-Angriffen), bis Satan in 6.6 kommt.</li>
 * </ul>
 */
public interface ArenaBoss {

    /** Lebewesen mit Trefferbox und Leben. */
    LivingEntity body();

    /** Phase 1..3: schaltet Angriffe frei, setzt Pause zwischen Angriffen und Tempo. */
    void setPhase(int phase, int pauseTicks, double speed);

    /** Jeden Tick, solange der Boss in der Arena ist. */
    void tick(List<Player> participants);

    /** Rueckkehr nach einer Welle: sofortiger Flaechenangriff mit groesserem Radius. */
    void slam(double radiusFactor);

    /** Verschwinden mit Effekt (Beginn einer Welle). */
    void vanish();

    /** Still entfernen (Scheitern, Abschalten, nach dem Tod). */
    void remove();

    /** Angriff, der gerade laeuft oder zuletzt lief (fuer /fr boss). */
    String currentAttack();

    /** Namen fuer /fr boss attack. */
    List<String> attackNames();

    /** Fuer Tests: diesen Angriff sofort beginnen. */
    boolean forceAttack(String name);

    /** 0.84.1 Labor: laeuft gerade ein Angriff? */
    default boolean attacking() {
        return false;
    }
}
