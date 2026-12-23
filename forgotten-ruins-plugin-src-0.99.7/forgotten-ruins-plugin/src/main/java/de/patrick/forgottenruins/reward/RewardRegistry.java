package de.patrick.forgottenruins.reward;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Wer welche Belohnung hat (Phase 6.7), gespeichert in {@code rewards.json}.
 * <p>
 * Je Belohnung gibt es genau eine gueltige Kennung (UUID im Item). Ein Item mit einer anderen Kennung ist eine
 * Faelschung oder ein altes Exemplar und zerfaellt. Dazu merkt sich das Register, wo das echte Stueck zuletzt
 * gesehen wurde (Spieler, Behaelter, aufgestellte Statue): Taucht dieselbe Kennung woanders auf, waehrend sie am
 * alten Ort noch liegt, ist sie kopiert.
 */
public final class RewardRegistry {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Gespeicherter Stand einer Belohnung. */
    public static final class Entry {
        /** gueltige Kennung, null = noch nie vergeben */
        public String id;
        /** zuletzt gesehen bei: player:&lt;uuid&gt;, block:&lt;welt&gt;;x;y;z, deco:&lt;uuid&gt;, drop:&lt;uuid&gt; */
        public String holder;
        /** lesbarer Name dazu (Spielername, "Truhe im Himmel" ...) */
        public String holderName;
        /** Zeitpunkt (ms) */
        public long seen;
        /** mit /fr reward revoke zurueckgenommen: alte Exemplare zerfallen, die naechste Truhe enthaelt die Belohnung wieder */
        public boolean revoked;
    }

    private static final class Data {
        Map<String, Entry> rewards = new HashMap<>();
        /** heaven / hell -> Ort der Belohnungstruhe (Welt-UUID;x;y;z), dorthin kehren verlorene Stuecke zurueck */
        Map<String, String> homes = new HashMap<>();
    }

    private final JavaPlugin plugin;
    private final Path file;
    private Data data = new Data();
    private boolean dirty;
    /**
     * rewards.json war nicht lesbar: dann gilt jedes Exemplar als echt (nichts zerfaellt) und die Datei wird nicht
     * ueberschrieben, bis sie repariert ist. Lieber eine moegliche Kopie als ein zerstoertes Unikat.
     */
    private boolean failOpen;

    public RewardRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("rewards.json");
    }

    // =====================================================================
    // Abfragen
    // =====================================================================

    public Entry entry(RewardType type) {
        return this.data.rewards.computeIfAbsent(type.id(), k -> new Entry());
    }

    /** Wurde die Belohnung mit /fr reward revoke zurueckgenommen? (legt keinen Eintrag an) */
    public boolean revoked(RewardType type) {
        Entry e = this.data.rewards.get(type.id());
        return e != null && e.revoked;
    }

    public boolean issued(RewardType type) {
        Entry e = this.data.rewards.get(type.id());
        return e != null && e.id != null;
    }

    /**
     * Ist das die gueltige Kennung dieser Belohnung? Gibt es zu dieser Belohnung gar keinen Eintrag (z. B. weil
     * rewards.json geloescht wurde), wird das erste Exemplar, das auftaucht, als echtes uebernommen.
     */
    public boolean isGenuine(RewardType type, String id) {
        if (id == null) return false;
        if (this.failOpen) return true;
        Entry e = this.data.rewards.get(type.id());
        if (e == null) {
            e = new Entry();
            e.id = id;
            e.seen = System.currentTimeMillis();
            this.data.rewards.put(type.id(), e);
            markDirty();
            this.plugin.getLogger().info(type.displayName() + " war nicht verzeichnet, Exemplar " + id.substring(0, Math.min(8, id.length()))
                    + " als echtes übernommen.");
            return true;
        }
        return e.id != null && e.id.equals(id);
    }

    // =====================================================================
    // Aendern
    // =====================================================================

    /** Neue Kennung vergeben. Ein bisheriges Exemplar wird damit ungueltig. */
    public String issue(RewardType type) {
        Entry e = entry(type);
        e.id = UUID.randomUUID().toString();
        e.revoked = false;
        e.holder = null;
        e.holderName = null;
        e.seen = System.currentTimeMillis();
        markDirty();
        return e.id;
    }

    /** Ganz zuruecksetzen: die Belohnung gilt wieder als nie vergeben (alte Exemplare zerfallen). */
    public void revoke(RewardType type) {
        Entry e = entry(type);
        e.id = null;
        e.revoked = true;
        e.holder = null;
        e.holderName = null;
        markDirty();
    }

    public void seen(RewardType type, String holder, String holderName) {
        Entry e = entry(type);
        if (holder.equals(e.holder) && System.currentTimeMillis() - e.seen < 60_000L) return;   // nicht bei jedem Blick speichern
        e.holder = holder;
        e.holderName = holderName;
        e.seen = System.currentTimeMillis();
        markDirty();
    }

    public void setHome(DimensionKind side, Location at) {
        if (at == null || at.getWorld() == null) return;
        this.data.homes.put(side.id(), at.getWorld().getUID() + ";" + at.getBlockX() + ";" + at.getBlockY() + ";" + at.getBlockZ());
        markDirty();
    }

    /** Ort der Belohnungstruhe dieser Seite, null wenn unbekannt oder die Welt fehlt. */
    public Location home(DimensionKind side) {
        return parseBlock(this.data.homes.get(side.id()));
    }

    // =====================================================================
    // Orte als Text
    // =====================================================================

    public static String playerHolder(UUID id) { return "player:" + id; }
    public static String decoHolder(UUID anchor) { return "deco:" + anchor; }
    public static String dropHolder(UUID entity) { return "drop:" + entity; }

    public static String blockHolder(Location l) {
        return "block:" + l.getWorld().getUID() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
    }

    /** "block:..." bzw. Welt;x;y;z in einen Ort umrechnen (null, wenn die Welt fehlt). */
    public static Location parseBlock(String s) {
        if (s == null) return null;
        if (s.startsWith("block:")) s = s.substring(6);
        try {
            String[] a = s.split(";");
            World w = Bukkit.getWorld(UUID.fromString(a[0]));
            if (w == null) return null;
            return new Location(w, Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
        } catch (RuntimeException e) {
            return null;
        }
    }

    // =====================================================================
    // Speichern
    // =====================================================================

    private void markDirty() {
        this.dirty = true;
    }

    public void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            Data d = GSON.fromJson(r, Data.class);
            if (d != null) {
                if (d.rewards == null) d.rewards = new HashMap<>();
                if (d.homes == null) d.homes = new HashMap<>();
                // 0.49.0 (SH1): Beelzebub heisst Satan
                Entry old = d.rewards.remove("beelzebub_statue");
                if (old != null) d.rewards.putIfAbsent("satan_statue", old);
                this.data = d;
            }
        } catch (IOException | RuntimeException e) {
            this.failOpen = true;
            this.plugin.getLogger().severe("rewards.json konnte nicht gelesen werden (" + e.getMessage() + "). Bis die Datei repariert ist, "
                    + "gelten alle Belohnungen als echt, und die Datei wird nicht überschrieben.");
        }
    }

    /** Speichern, wenn sich etwas geaendert hat (alle paar Sekunden aus dem Tick und beim Beenden). */
    public void saveIfDirty() {
        if (!this.dirty || this.failOpen) return;
        this.dirty = false;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("rewards.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(this.data, w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            this.plugin.getLogger().warning("rewards.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    /** Fuer /fr reward: eine Zeile je Belohnung. */
    public Map<RewardType, String> describe() {
        Map<RewardType, String> out = new EnumMap<>(RewardType.class);
        for (RewardType t : RewardType.values()) {
            Entry e = this.data.rewards.get(t.id());
            if (e == null || e.id == null) {
                out.put(t, e != null && e.revoked ? "zurückgenommen (kommt in die nächste Belohnungstruhe)" : "noch nicht vergeben");
                continue;
            }
            String where = e.holderName != null ? e.holderName : "noch nicht gesehen";
            long min = Math.max(0, (System.currentTimeMillis() - e.seen) / 60_000L);
            out.put(t, "zuletzt: " + where + " (vor " + min + " min), Kennung " + e.id.substring(0, 8));
        }
        return out;
    }
}
