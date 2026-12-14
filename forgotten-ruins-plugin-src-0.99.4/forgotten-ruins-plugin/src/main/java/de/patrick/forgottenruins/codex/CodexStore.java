package de.patrick.forgottenruins.codex;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Codex je Spieler (Phase 6.1), gespeichert in {@code codex.json}.
 * <p>
 * Der Inhalt des Buchs steht hier und nicht im Item: Das Item ist nur der Schluessel zum eigenen Codex. Eine Kopie
 * des Items bringt also keine Seiten mit, und verloren geht beim Verlust des Items nichts.
 */
public final class CodexStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Gespeicherter Stand eines Spielers. */
    public static final class Entry {
        /** gueltige Kennung des Buchs; ein Item mit anderer Kennung ist alt oder kopiert und zerfaellt */
        public String id;
        /** letzter bekannter Name des Besitzers (fuer die Beschriftung und /fr codex) */
        public String name;
        /** eingetragene Seiten (Schritt 2), in der Reihenfolge des Eintragens */
        public List<String> pages = new ArrayList<>();
        /** Buch wartet darauf, beim naechsten Betreten oder Wiederbeleben ins Inventar zu kommen */
        public boolean pending;
        /** wann das Buch zum ersten Mal ausgegeben wurde (ms) */
        public long since;
        /** CO3 (0.44): erfuellte Aufgaben (zaehlen sofort, auch bevor sie im Buch stehen) */
        public List<String> tasksDone = new ArrayList<>();
        /** Aufgaben, deren XP schon ausgezahlt sind (erst wenn sie sichtbar und erfuellt sind) */
        public List<String> tasksPaid = new ArrayList<>();
        /** Aufgaben, die schon einmal im Buch standen (fuer die Meldung „Neue Aufgabe“) */
        public List<String> tasksSeen = new ArrayList<>();
        /** Merker: gesammelte Statuen ("engel:0"), Tor gesehen, Dimension betreten, Kathedrale erreicht */
        public List<String> flags = new ArrayList<>();
        /** Erster gefundener Ort je Welt (Typ, z. B. CHURCH): dort beginnt die Kette der Fund-Aufgaben. */
        public String firstOverworld, firstNether;
        /** TP1b (0.77): Einband des Codex ("kreuzritter", "satanist") oder null fuer den normalen */
        public String skin;
    }

    private static final class Data {
        int version = 1;
        Map<String, Entry> players = new HashMap<>();
    }

    private final JavaPlugin plugin;
    private final Path file;
    private Data data = new Data();
    private boolean dirty;
    /** Datei nicht lesbar: nichts ueberschreiben und keine Buecher zerfallen lassen, bis sie repariert ist. */
    private boolean failOpen;

    public CodexStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("codex.json");
    }

    public void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            Data d = GSON.fromJson(r, Data.class);
            if (d != null) {
                if (d.players == null) d.players = new HashMap<>();
                for (Entry e : d.players.values()) {
                    if (e.pages == null) e.pages = new ArrayList<>();
                    if (e.tasksDone == null) e.tasksDone = new ArrayList<>();
                    if (e.tasksPaid == null) e.tasksPaid = new ArrayList<>();
                    if (e.tasksSeen == null) e.tasksSeen = new ArrayList<>();
                    if (e.flags == null) e.flags = new ArrayList<>();
                    // 0.49.0 (SH1): Beelzebub heisst Satan (beelzebubs_fliegen bleibt)
                    for (List<String> list : List.of(e.pages, e.tasksDone, e.tasksPaid, e.tasksSeen)) {
                        list.replaceAll(s -> switch (s) {
                            case "beelzebub" -> "satan";
                            case "schwert_beelzebub" -> "schwert_satan";
                            case "statue_beelzebub" -> "statue_satan";
                            case "ne_beelzebub" -> "ne_satan";
                            default -> s;
                        });
                    }
                }
                this.data = d;
            }
        } catch (IOException | RuntimeException e) {
            this.failOpen = true;
            this.plugin.getLogger().severe("codex.json nicht lesbar (" + e.getMessage() + "). Die Datei wird nicht überschrieben, "
                    + "bis sie repariert ist; bis dahin gilt jedes Codex-Buch als echt.");
        }
    }

    public boolean failOpen() {
        return this.failOpen;
    }

    /** Eintrag des Spielers oder null, wenn er noch nie ein Buch bekommen hat. */
    public Entry get(UUID player) {
        return this.data.players.get(player.toString());
    }

    /** Neues Buch fuer den Spieler: neue Kennung, ein bisheriges Exemplar zerfaellt. Seiten bleiben erhalten. */
    public Entry issue(UUID player, String name) {
        Entry e = this.data.players.computeIfAbsent(player.toString(), k -> new Entry());
        e.id = UUID.randomUUID().toString();
        e.name = name;
        e.pending = false;
        if (e.since == 0) e.since = System.currentTimeMillis();
        this.dirty = true;
        return e;
    }

    /** Ist das die gueltige Kennung des Buchs dieses Besitzers? */
    public boolean isGenuine(UUID owner, String id) {
        if (this.failOpen) return true;
        Entry e = get(owner);
        return e != null && e.id != null && e.id.equals(id);
    }

    public void setPending(UUID player, boolean pending) {
        Entry e = get(player);
        if (e == null || e.pending == pending) return;
        e.pending = pending;
        this.dirty = true;
    }

    public void rename(UUID player, String name) {
        Entry e = get(player);
        if (e == null || name.equals(e.name)) return;
        e.name = name;
        this.dirty = true;
    }

    /** Seite eintragen. False, wenn sie schon drin war oder es keinen Codex gibt. */
    public boolean addPage(UUID player, String pageId) {
        Entry e = get(player);
        if (e == null || e.pages.contains(pageId)) return false;
        e.pages.add(pageId);
        this.dirty = true;
        return true;
    }

    /** Element zu einer Liste des Eintrags hinzufuegen; true, wenn es neu war. */
    public boolean addTo(List<String> list, String value) {
        if (list.contains(value)) return false;
        list.add(value);
        this.dirty = true;
        return true;
    }

    public void markDirty() {
        this.dirty = true;
    }

    /** Aufgaben und Merker loeschen (zum Testen). */
    public void clearTasks(UUID player) {
        Entry e = get(player);
        if (e == null) return;
        e.tasksDone.clear();
        e.tasksPaid.clear();
        e.tasksSeen.clear();
        e.flags.clear();
        e.firstOverworld = null;
        e.firstNether = null;
        this.dirty = true;
    }

    /** Alle Seiten loeschen (zum Testen). */
    public void clearPages(UUID player) {
        Entry e = get(player);
        if (e == null || e.pages.isEmpty()) return;
        e.pages.clear();
        this.dirty = true;
    }

    /** Eintrag ganz entfernen: beim naechsten Betreten gibt es ein neues, leeres Buch (zum Testen). */
    public void forget(UUID player) {
        if (this.data.players.remove(player.toString()) != null) this.dirty = true;
    }

    public int size() {
        return this.data.players.size();
    }

    public void saveIfDirty() {
        if (!this.dirty) return;
        save();
    }

    public void save() {
        if (this.failOpen) return;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("codex.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(this.data, w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        } catch (IOException e) {
            this.plugin.getLogger().warning("codex.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
