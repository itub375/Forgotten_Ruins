package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 0.65 (Wunsch 11–16): Kampfmusik fuer Ophaniel. Je Phase ein Stueck (Ressourcenpaket
 * {@code forgotten_ruins:music.ophaniel_phase1..3}, aus Patricks MP3s). Ein Stueck beginnt mit seiner Phase und laeuft,
 * bis die naechste Phase beginnt; ist die Phase laenger als das Stueck, faengt es von vorn an.
 * <p>
 * Wer die Arena betritt, hoert das laufende Stueck von Anfang an (Minecraft kann nicht mittendrin einsetzen); wer die
 * Arena verlaesst, hoert es nicht mehr. Kategorie "Schallplatten/Notenbloecke" (Regler „Jukebox/Noteblocks“), dazu wird
 * die normale Minecraft-Musik angehalten.
 */
final class BossMusic {

    private static final String[] KEYS = {"forgotten_ruins:music.ophaniel_phase1", "forgotten_ruins:music.ophaniel_phase2",
            "forgotten_ruins:music.ophaniel_phase3"};
    /** Laenge der Stuecke in Sekunden (Patricks Dateien: je 814,6 s). */
    private static final double[] DEFAULT_SECONDS = {814.58, 814.58, 814.58};

    private int track = -1;
    /** Servertick, an dem jeder Hoerer sein Stueck gestartet hat. */
    private final java.util.Map<UUID, Integer> started = new java.util.HashMap<>();

    static boolean enabled() {
        return BalanceFile.b("bosses.ophaniel.music.enabled", true);
    }

    private static int lengthTicks(int track) {
        List<Double> secs = BalanceFile.root().getDoubleList("bosses.ophaniel.music.length-seconds");
        double s = track < secs.size() && secs.get(track) > 1 ? secs.get(track) : DEFAULT_SECONDS[track];
        return (int) Math.round(s * 20);
    }

    private static float volume() {
        return (float) BalanceFile.d("bosses.ophaniel.music.volume", 1.0);
    }

    int track() {
        return this.track;
    }

    /** Stueck fuer Phase 1..3 starten (laufendes verstummt). Gleiches Stueck: nichts tun. */
    void play(int phase, List<Player> listeners) {
        int t = Math.max(1, Math.min(3, phase)) - 1;
        if (!enabled() || t == this.track) return;
        stop();
        this.track = t;
        tick(listeners);
    }

    /** Neue Hoerer einsetzen, abgelaufene Stuecke neu starten, Hoerer ausserhalb der Arena stummschalten. */
    void tick(List<Player> listeners) {
        if (this.track < 0) return;
        int now = Bukkit.getCurrentTick();
        int len = lengthTicks(this.track);
        Set<UUID> here = new HashSet<>();
        for (Player p : listeners) {
            here.add(p.getUniqueId());
            Integer at = this.started.get(p.getUniqueId());
            if (at == null || now - at >= len) {
                if (at != null) p.stopSound(KEYS[this.track], SoundCategory.RECORDS);
                p.stopSound(SoundCategory.MUSIC);                    // Minecraft-Musik aus
                p.playSound(p, KEYS[this.track], SoundCategory.RECORDS, volume(), 1.0f);
                this.started.put(p.getUniqueId(), now);
            } else if ((now - at) % 200 == 0) {
                p.stopSound(SoundCategory.MUSIC);
            }
        }
        for (java.util.Iterator<UUID> it = this.started.keySet().iterator(); it.hasNext(); ) {
            UUID id = it.next();
            if (here.contains(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.stopSound(KEYS[this.track], SoundCategory.RECORDS);
            it.remove();
        }
    }

    /** Alles verstummt (Sieg, Niederlage, Abbruch, naechstes Stueck). */
    void stop() {
        if (this.track >= 0) {
            for (UUID id : this.started.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.stopSound(KEYS[this.track], SoundCategory.RECORDS);
            }
        }
        this.started.clear();
        this.track = -1;
    }
}
