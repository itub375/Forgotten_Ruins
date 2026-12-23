package de.patrick.forgottenruins.site;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 0.30.1: Ortssuche im Nether mit Hoehe.
 * <p>
 * In der Oberwelt reicht eine Stelle x/z: man fliegt hin und sieht den Ort. Im Nether liegen mehrere Boeden
 * uebereinander, und ob und auf welcher Hoehe das Plugin einen Ort baut, steht erst fest, wenn die Umgebung geladen
 * und geprueft ist. Ein noch nicht gebauter Ort hat also keine Hoehe.
 * <p>
 * Deshalb erkundet diese Suche den naechsten Kandidaten selbst: Sie laedt den Chunk, in dem der Weltgenerator den Ort
 * vorschlaegt (dabei entsteht der Plan), laesst den Planer sofort bauen, auch ohne Spieler in der Naehe, und meldet
 * die genaue Stelle mit Hoehe. Passt dort nichts (zu uneben, Lava, Decke zu tief), sagt sie warum und nimmt den
 * naechsten Kandidaten, hoechstens {@link #MAX_ATTEMPTS} Mal.
 */
public final class NetherScout {

    /** So viele Kandidaten werden hoechstens erkundet. */
    static final int MAX_ATTEMPTS = 6;
    /** Suchweite (Nether-Bloecke). 1600 im Nether entsprechen 12800 in der Oberwelt. */
    public static final int RADIUS = 1600;
    /** Wartezeit je Kandidat, danach weiter (Sekunden). */
    private static final int TIMEOUT = 150;

    /** 0.33: Das Kloster ist gut zwanzigmal so gross wie der Altar (Laden, Suche, Bau): mehr Zeit. */
    private static int timeout(SiteType t) {
        return t == SiteType.MONASTERY ? 360 : TIMEOUT;
    }
    /** So lange nach dem Laden des Chunks auf den Plan des Weltgenerators warten (Sekunden). */
    private static final int GRACE = 5;

    private final class Job {
        final UUID player;
        final UUID world;
        final SiteType type;
        final int fromX, fromZ;
        final Set<Long> tried = new HashSet<>();
        int attempt;
        // aktueller Kandidat
        int cx, cz, bx, bz;
        long started;
        boolean requested, ticket, forcedSaid;
        long loadedAt;

        Job(UUID player, UUID world, SiteType type, int fromX, int fromZ) {
            this.player = player;
            this.world = world;
            this.type = type;
            this.fromX = fromX;
            this.fromZ = fromZ;
        }
    }

    private final JavaPlugin plugin;
    private final SiteManager sites;
    private final SiteLocator locator;
    private final Map<UUID, Job> jobs = new HashMap<>();

    NetherScout(JavaPlugin plugin, SiteManager sites, SiteLocator locator) {
        this.plugin = plugin;
        this.sites = sites;
        this.locator = locator;
    }

    // =====================================================================
    // Welten
    // =====================================================================

    /** Der Nether des Servers (nicht die Hoelle des Plugins), sonst null. */
    public static World netherWorld() {
        for (World w : Bukkit.getWorlds()) if (Realm.of(w) == Realm.NETHER) return w;
        return null;
    }

    /**
     * Welt und Suchmitte fuer einen Nether-Befehl: im Nether die eigene Position, in der Oberwelt die passende
     * Nether-Stelle (x/8, z/8), sonst null.
     */
    public static double[] netherOrigin(org.bukkit.Location from) {
        Realm r = Realm.of(from.getWorld());
        if (r == Realm.NETHER) return new double[] {from.getX(), from.getZ()};
        if (r == Realm.OVERWORLD) return new double[] {from.getX() / 8, from.getZ() / 8};
        return null;
    }

    // =====================================================================
    // Start
    // =====================================================================

    /** Suche starten (ersetzt eine laufende Suche dieses Spielers). */
    public void start(Player p, World nether, double x, double z, SiteType type) {
        Job old = this.jobs.remove(p.getUniqueId());
        if (old != null) release(old);
        Job j = new Job(p.getUniqueId(), nether.getUID(), type, (int) Math.floor(x), (int) Math.floor(z));
        if (next(j, p, nether)) this.jobs.put(p.getUniqueId(), j);
    }

    /** Laufende Suche abbrechen. */
    public boolean cancel(Player p) {
        Job j = this.jobs.remove(p.getUniqueId());
        if (j == null) return false;
        release(j);
        return true;
    }

    /** Naechsten Kandidaten waehlen. False, wenn die Suche damit beendet ist (gefunden oder nichts mehr). */
    private boolean next(Job j, Player p, World w) {
        SiteLocator.Hit h = this.locator.nearest(w, j.fromX, j.fromZ, j.type, RADIUS, null, j.tried);
        if (h == null) {
            p.sendMessage(Component.text(kein(j.type) + " im Nether im Umkreis von " + RADIUS + " Blöcken"
                    + (j.attempt > 0 ? " mehr (" + j.attempt + " Stellen erkundet)." : ".")
                    + " Versuch es von einer anderen Stelle aus, oder lege mit /fr nether plan " + j.type.id()
                    + " " + einen(j.type) + " an deiner Position an.", NamedTextColor.RED));
            return false;
        }
        if (h.built() && h.site() != null) {
            p.sendMessage(found(h.site(), p, j.attempt > 0));
            return false;
        }
        if (j.attempt >= MAX_ATTEMPTS) {
            p.sendMessage(Component.text("Nach " + j.attempt + " erkundeten Stellen aufgegeben. Gründe stehen oben; "
                    + "Stand aller Pläne: /fr nether plan", NamedTextColor.RED));
            return false;
        }
        j.attempt++;
        j.cx = h.x() >> 4;
        j.cz = h.z() >> 4;
        j.bx = h.x();
        j.bz = h.z();
        j.started = System.currentTimeMillis();
        j.requested = false;
        j.loadedAt = 0;
        j.forcedSaid = false;
        j.tried.add(SiteLocator.chunkKey(j.cx, j.cz));
        long d = Math.round(Math.hypot(h.x() - j.fromX, h.z() - j.fromZ));
        p.sendMessage(Component.text("Erkunde " + j.type.displayName() + "-Stelle " + j.attempt + " bei " + h.x() + " / " + h.z()
                + " (" + d + " Blöcke) … Die Umgebung wird geladen und geprüft, das dauert etwa "
                + (j.type == SiteType.MONASTERY ? "1–3 Minuten" : "10–30 Sekunden") + ".", NamedTextColor.GRAY));
        return true;
    }

    // =====================================================================
    // Tick (jede Sekunde)
    // =====================================================================

    public void tick() {
        Iterator<Map.Entry<UUID, Job>> it = this.jobs.entrySet().iterator();
        while (it.hasNext()) {
            Job j = it.next().getValue();
            Player p = Bukkit.getPlayer(j.player);
            World w = Bukkit.getWorld(j.world);
            if (p == null || w == null) {
                release(j);
                it.remove();
                continue;
            }
            if (!step(j, p, w)) {
                release(j);
                it.remove();
            }
        }
    }

    /** Ein Schritt. False = Suche beendet. */
    private boolean step(Job j, Player p, World w) {
        // gebaut?
        Site s = this.locator.builtNear(w, j.bx, j.bz, j.type, 64, null);
        if (s != null) {
            p.sendMessage(found(s, p, true));
            return false;
        }
        SitePlanner planner = this.sites.planner();
        String state = planner == null ? null : planner.stateNear(w, j.type, j.bx, j.bz);   // 0.33.1: nur dieser Typ
        if ("REJECTED".equals(state)) {
            String why = planner.noteNear(w, j.type, j.bx, j.bz);
            p.sendMessage(Component.text("Stelle " + j.attempt + " (" + j.bx + " / " + j.bz + "): dort passt " + keinN(j.type) + (why == null ? "." : ": " + why), NamedTextColor.GOLD));
            releaseTicket(j, w);
            return next(j, p, w);
        }
        if (state != null) {                                                // Plan da: bauen lassen, auch ohne Spieler
            planner.force(w, j.type, j.bx, j.bz);
            if (!j.forcedSaid && "PENDING".equals(state)) {
                j.forcedSaid = true;
                p.sendMessage(Component.text("Der Weltgenerator hat dort " + einen(j.type)
                        + " vorgeschlagen. Das Plugin sucht jetzt die passende Stelle …", NamedTextColor.GRAY));
            }
        } else if (!j.requested) {                                          // Chunk erzeugen: dabei entsteht der Plan
            j.requested = true;
            final int cx = j.cx, cz = j.cz;
            w.getChunkAtAsync(cx, cz, true, false).thenAccept(ch -> {
                if (ch == null || !this.jobs.containsValue(j)) return;
                if (!j.ticket) {
                    w.addPluginChunkTicket(cx, cz, this.plugin);
                    j.ticket = true;
                }
            });
        } else if (w.isChunkLoaded(j.cx, j.cz)) {
            if (j.loadedAt == 0) j.loadedAt = System.currentTimeMillis();
            else if (System.currentTimeMillis() - j.loadedAt > GRACE * 1000L && planner != null) {
                // 0.33.1: kein Vorschlag des Weltgenerators (Gegend frueher erzeugt): Plan selbst anlegen und bauen
                planner.ensurePlan(w, j.type, j.bx, j.bz, true);
                p.sendMessage(Component.text("Der Weltgenerator hat dort nichts gemeldet (Gegend schon früher erzeugt). "
                        + "Das Plugin legt den Plan selbst an und sucht die passende Stelle …", NamedTextColor.GRAY));
            }
        }
        if (System.currentTimeMillis() - j.started > timeout(j.type) * 1000L) {
            p.sendMessage(Component.text("Stelle " + j.attempt + " (" + j.bx + " / " + j.bz + "): nach " + timeout(j.type)
                    + " Sekunden noch nicht fertig, ich nehme die nächste. Stand: /fr nether plan", NamedTextColor.GOLD));
            releaseTicket(j, w);
            return next(j, p, w);
        }
        return true;
    }

    private void release(Job j) {
        World w = Bukkit.getWorld(j.world);
        if (w != null) releaseTicket(j, w);
    }

    private void releaseTicket(Job j, World w) {
        if (!j.ticket) return;
        w.removePluginChunkTicket(j.cx, j.cz, this.plugin);
        j.ticket = false;
    }

    // =====================================================================
    // Meldungen mit Hoehe
    // =====================================================================

    /** Antwort: Ort gefunden, mit Standplatz (x y z) zum Anklicken und Entfernung. */
    Component found(Site s, Player p, boolean fresh) {
        return Component.text((fresh ? "Gefunden: " + s.type.displayName() : naechster(s.type)) + " im Nether bei ", NamedTextColor.GREEN)
                .append(line(s, p));
    }

    /**
     * Koordinaten eines Ortes als klickbarer Teleport: Standplatz auf dem Boden neben dem Ort (x y z), dazu Herz und
     * Entfernung. Aus der Oberwelt wird mit /execute in den Nether teleportiert.
     */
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

    /**
     * Platz zum Stehen am Ort: im geladenen Chunk ein freier Platz (fester Block, zwei Luft) nahe dem Herz in
     * Bodenhoehe, sonst knapp vor der Grundflaeche auf der Bodenhoehe aus dem Bauplan (dort hat das Plugin das
     * Gelaende angeglichen). Rueckgabe x, y (Fuesse), z.
     */
    static int[] standSpot(Site s) {
        World w = s.world();
        Layout l = s.layout();
        int floor = s.placement.oy() + l.intIn("terrain", "floor_y", 1) - 1;    // Block, auf dem man steht
        int[] r = SiteSearch.rect(s.placement);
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

    // Artikel (Altar und Friedhof maennlich, Kirche weiblich, Kloster saechlich)

    private static String kein(SiteType t) {
        return (t == SiteType.CHURCH ? "Keine " : "Kein ") + t.displayName();
    }

    /** Nominativ klein: "kein Altar", "keine Kirche". */
    private static String keinN(SiteType t) {
        return (t == SiteType.CHURCH ? "keine " : "kein ") + t.displayName();
    }

    private static String keinen(SiteType t) {
        return (t == SiteType.CHURCH ? "keine " : t == SiteType.MONASTERY ? "kein " : "keinen ") + t.displayName();
    }

    private static String einen(SiteType t) {
        return (t == SiteType.CHURCH ? "eine " : t == SiteType.MONASTERY ? "ein " : "einen ") + t.displayName();
    }

    private static String naechster(SiteType t) {
        return (t == SiteType.CHURCH ? "Nächste " : t == SiteType.MONASTERY ? "Nächstes " : "Nächster ") + t.displayName();
    }
}
