package de.patrick.forgottenruins.statue;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Blinzeln: Wer eine wache Statue 7-10 Sekunden ununterbrochen ansieht, muss blinzeln. Waehrend die Augen
 * zu sind, sieht der Spieler nichts. Kurzes Wegsehen baut den Zaehler nur langsam ab.
 * Das Bild wird ueber ein bildschirmfuellendes Zeichen der Schrift forgotten_ruins:blink als Titel gezeigt.
 */
public final class BlinkTracker {

    public static final int STARE_MIN_TICKS = 140;
    public static final int STARE_MAX_TICKS = 200;
    /** Wie schnell der Zaehler beim Wegsehen sinkt (pro Tick). 2 = eine Sekunde Wegsehen nimmt zwei Sekunden Starren zurueck. */
    public static final int LOOK_AWAY_DECAY = 2;
    /** Augen zu: Einblenden + Halten + Ausblenden des Titels. */
    public static final int FADE_IN = 2, HOLD = 2, FADE_OUT = 2;
    public static final int BLINK_TICKS = FADE_IN + HOLD + FADE_OUT;

    private static final Component EYELIDS = Component.text("").font(Key.key("forgotten_ruins", "blink"));
    private static final Title.Times TIMES = Title.Times.times(ticks(FADE_IN), ticks(HOLD), ticks(FADE_OUT));

    private static final class State {
        int stare;
        int threshold = nextThreshold();
        int closed;
    }

    private final Map<UUID, State> states = new HashMap<>();

    /**
     * Einmal pro Tick und Spieler aufrufen.
     * @param staring sieht der Spieler gerade eine wache Statue an?
     * @param rate    1 = normal, 2 = eine wuetende Statue (blinzelt doppelt so schnell)
     * @return true, wenn der Spieler genau jetzt zu blinzeln beginnt
     */
    public boolean tick(Player p, boolean staring, int rate) {
        State s = this.states.computeIfAbsent(p.getUniqueId(), id -> new State());
        if (s.closed > 0) {
            s.closed--;
            return false;
        }
        if (!staring) {
            s.stare = Math.max(0, s.stare - LOOK_AWAY_DECAY);
            return false;
        }
        s.stare += Math.max(1, rate);
        if (s.stare < s.threshold) return false;
        blink(p);
        return true;
    }

    /** Augen schliessen (auch fuer /fr blink). */
    public void blink(Player p) {
        State s = this.states.computeIfAbsent(p.getUniqueId(), id -> new State());
        s.stare = 0;
        s.threshold = nextThreshold();
        s.closed = BLINK_TICKS;
        p.showTitle(Title.title(EYELIDS, Component.empty(), TIMES));
    }

    /** Augen zu = sieht nichts. Gezaehlt wird die Zeit, in der der Titel fast deckend ist. */
    public boolean isBlinking(Player p) {
        State s = this.states.get(p.getUniqueId());
        return s != null && s.closed > 0;
    }

    public void forget(UUID player) {
        this.states.remove(player);
    }

    private static int nextThreshold() {
        return ThreadLocalRandom.current().nextInt(STARE_MIN_TICKS, STARE_MAX_TICKS + 1);
    }

    private static Duration ticks(int t) {
        return Duration.ofMillis(t * 50L);
    }
}
