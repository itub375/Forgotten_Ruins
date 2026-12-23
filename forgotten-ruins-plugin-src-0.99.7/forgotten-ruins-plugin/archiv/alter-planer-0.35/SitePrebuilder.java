package de.patrick.forgottenruins.site;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 0.32: Vorlauf. Orte entstehen, bevor ein Spieler in die Naehe kommt.
 * <p>
 * Der Weltgenerator schlaegt einen Ort erst vor, wenn der Chunk mit seinem Startpunkt erzeugt wird, und das passiert
 * normalerweise erst am Rand der Sichtweite eines Spielers. Der Vorlauf rechnet aus dem Strukturraster aus, wo als
 * Naechstes Orte entstehen werden (um jeden Spieler und um den Spawn, in Oberwelt und Nether), und laesst genau diese
 * Chunks im Hintergrund erzeugen. Dabei entsteht der Plan, und der Planer baut ihn sofort (Einstellung
 * {@code structures.prebuild}), auch ohne Spieler. Beim ersten Start einer Welt entstehen so die Orte rund um den
 * Spawn, bevor jemand spielt.
 * <p>
 * Immer nur ein Ort zur Zeit: Solange gebaut wird oder ein Plan wartet, fordert der Vorlauf nichts Neues an.
 */
public final class SitePrebuilder {

    private final JavaPlugin plugin;
    private final SiteManager sites;
    private final int radius, netherRadius;
    /** Schon angeforderte Rasterzellen je Welt (nicht noch einmal). */
    private final Map<UUID, Set<Long>> requested = new HashMap<>();
    private boolean waiting;
    private long waitUntil;
    private int started;

    SitePrebuilder(JavaPlugin plugin, SiteManager sites) {
        this.plugin = plugin;
        this.sites = sites;
        this.radius = Math.max(0, plugin.getConfig().getInt("structures.prebuild-radius", 512));
        this.netherRadius = Math.max(0, plugin.getConfig().getInt("structures.prebuild-radius-nether", 256));
    }

    /** Alle 5 Sekunden. */
    void tick() {
        SitePlanner planner = this.sites.planner();
        SiteLocator locator = this.sites.locator();
        if (planner == null || locator == null || !planner.prebuild()) return;
        if (this.waiting || System.currentTimeMillis() < this.waitUntil) return;
        if (planner.busy()) return;
        World bestW = null;
        int[] best = null;
        SiteType bestT = null;
        for (World w : Bukkit.getWorlds()) {
            Realm realm = Realm.of(w);
            if (realm != Realm.OVERWORLD && realm != Realm.NETHER) continue;
            if (this.sites.worldgen(w)) continue;                          // 0.34: entsteht mit den Chunks
            int r = realm == Realm.NETHER ? this.netherRadius : this.radius;
            if (r <= 0) continue;
            Set<Long> skip = this.requested.computeIfAbsent(w.getUID(), k -> new HashSet<>());
            for (double[] c : centers(w, realm)) {
                for (SiteType t : SiteType.values()) {
                    if (!locator.natural(w, t)) continue;
                    int[] hit = locator.ungenerated(w, (int) c[0], (int) c[1], t, r, skip);
                    if (hit == null) continue;
                    double d = hit[2] + c[2];                                   // Spieler vor Spawn
                    if (best == null || d < best[2]) {
                        best = new int[] {hit[0], hit[1], (int) d};
                        bestW = w;
                        bestT = t;
                    }
                }
            }
        }
        if (best == null) return;
        final World w = bestW;
        final int cx = best[0], cz = best[1];
        final SiteType type = bestT;
        this.requested.get(w.getUID()).add(SiteLocator.chunkKey(cx, cz));
        this.waiting = true;
        this.started++;
        w.getChunkAtAsync(cx, cz, true, false).whenComplete((ch, err) -> {
            this.waiting = false;
            this.waitUntil = System.currentTimeMillis() + 3000;              // Zeit fuer das Strukturereignis
            // 0.33.1 (Nether): kommt kein Vorschlag des Weltgenerators (Gegend frueher erzeugt), Plan selbst anlegen
            if (Realm.of(w) == Realm.NETHER) {
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    SitePlanner pl = this.sites.planner();
                    if (pl != null) pl.ensurePlan(w, type, (cx << 4) + 8, (cz << 4) + 8, false);
                }, 60L);
            }
        });
    }

    /** Suchmitten: Spieler (Entfernung zaehlt voll) und der Spawn (mit Aufschlag, Spieler gehen vor). */
    private static List<double[]> centers(World w, Realm realm) {
        List<double[]> out = new ArrayList<>();
        for (Player p : w.getPlayers()) out.add(new double[] {p.getX(), p.getZ(), 0});
        Location spawn;
        if (realm == Realm.NETHER) {
            World over = null;
            for (World o : Bukkit.getWorlds()) if (Realm.of(o) == Realm.OVERWORLD) { over = o; break; }
            spawn = over == null ? new Location(w, 0, 64, 0) : over.getSpawnLocation();
            out.add(new double[] {spawn.getX() / 8, spawn.getZ() / 8, 256});
        } else {
            spawn = w.getSpawnLocation();
            out.add(new double[] {spawn.getX(), spawn.getZ(), 256});
        }
        return out;
    }

    /** Fuer /fr plan: Stand des Vorlaufs. */
    String describe() {
        return "Vorlauf: " + (this.sites.planner() != null && this.sites.planner().prebuild() ? "an" : "aus")
                + " (Umkreis " + this.radius + ", Nether " + this.netherRadius + "), " + this.started + " Stellen angefordert"
                + (this.waiting ? ", erzeugt gerade" : "");
    }
}
