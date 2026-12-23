package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.dimension.CathedralManager;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.gate.GateData;
import de.patrick.forgottenruins.gate.GateManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.site.Realm;
import de.patrick.forgottenruins.site.Site;
import de.patrick.forgottenruins.site.SiteManager;
import de.patrick.forgottenruins.site.SiteType;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Aufgaben im Codex (CO3, 0.44) und die Erfolge, an denen sie haengen. Liste von Patrick (02.11.2026).
 * <ul>
 *   <li><b>Startaufgabe</b> „Finde eine Ruine“: erfuellt mit dem ersten Fund-Erfolg (Altar, Friedhof, Kirche, Kloster,
 *       in Oberwelt oder Nether). Fund = bis 12 Bloecke an die Struktur heran.</li>
 *   <li><b>Oberwelt</b>: erscheint nach der Startaufgabe. Jede Aufgabe hat eine eigene Bedingung, wann sie im Buch
 *       auftaucht (z. B. „Finde einen Friedhof“ nach dem Altar, oder sofort, wenn der Friedhof der erste Fund war).</li>
 *   <li><b>Nether</b>: erscheint erst, wenn man im Nether eine Ruine gefunden hat; gleicher Aufbau.</li>
 * </ul>
 * Erfuellt zaehlt sofort, auch bevor die Aufgabe im Buch steht. Die XP gibt es, sobald sie sichtbar und erfuellt ist:
 * {@code codex.tasks.xp} mal {@code xp-factor} hoch (Rang − 1). Der Rang steht je Aufgabe unten (1 Funde ... 5 grosser Boss).
 */
public final class CodexTasks {

    public enum Group { START, OVERWORLD, NETHER }

    /**
     * Eine Aufgabe. {@code goal} &gt; 0: Zaehler im Text („(3/6)“). {@code text} ist der deutsche Text (auch
     * Rueckfall, falls das Ressourcenpaket den Schluessel nicht kennt); daraus schaetzt das Buch die Zeilen.
     */
    public record Task(String id, Group group, int rank, int goal, String text) {
        public String key() {
            return "codex.forgotten_ruins.task." + this.id;
        }
    }

    /** Ids der Figuren v0–v5 (Erfolge {@code ruins/angel/<id>} bzw. {@code ruins/devil/<id>}). */
    public static final String[] ANGELS = {"uriel", "azrael", "jophiel", "raphael", "gabriel", "camael"};
    public static final String[] DEVILS = {"asmoday", "aym", "amon", "focalor", "morax", "malphas"};

    /** Fund-Reichweite um die Struktur (Bloecke). */
    public static final int FIND_RANGE = 12;
    /** So nah muss man an das Tor (Himmelstreppe bzw. Hoellenschlund), damit es als gefunden gilt. */
    public static final int GATE_RANGE = 24;

    public static final Task FIND_RUIN = new Task("find_ruin", Group.START, 1, 0, "Finde eine Ruine");

    public static final List<Task> TASKS = List.of(
            FIND_RUIN,
            new Task("ow_shrine", Group.OVERWORLD, 1, 0, "Finde einen Altar"),
            new Task("ow_graveyard", Group.OVERWORLD, 1, 0, "Finde einen Friedhof"),
            new Task("ow_church", Group.OVERWORLD, 1, 0, "Finde eine Kirche"),
            new Task("ow_monastery", Group.OVERWORLD, 1, 0, "Finde ein Kloster"),
            new Task("ow_angels", Group.OVERWORLD, 2, 6, "Sammle alle Statuen der Engel (%s/%s)"),
            new Task("ow_michael", Group.OVERWORLD, 2, 0, "Besiege Michael"),
            new Task("ow_stairs", Group.OVERWORLD, 3, 0, "Finde die Treppe zum Himmel"),
            new Task("ow_gate", Group.OVERWORLD, 3, 7, "Schließe die Tore des Himmels auf (%s/%s)"),
            new Task("ow_cathedral", Group.OVERWORLD, 4, 0, "Begebe dich zur Kathedrale"),
            new Task("ow_servants", Group.OVERWORLD, 4, 5, "Besiege die Engel (%s/%s)"),
            new Task("ow_ophaniel", Group.OVERWORLD, 5, 0, "Besiege Ophaniel"),

            new Task("ne_shrine", Group.NETHER, 1, 0, "Finde einen Nether-Altar"),
            new Task("ne_church", Group.NETHER, 1, 0, "Finde eine Nether-Kirche"),
            new Task("ne_monastery", Group.NETHER, 1, 0, "Finde ein Nether-Kloster"),
            new Task("ne_devils", Group.NETHER, 2, 6, "Sammle alle Statuen der Teufel (%s/%s)"),
            new Task("ne_behemoth", Group.NETHER, 2, 0, "Besiege Behemoth"),
            new Task("ne_maw", Group.NETHER, 3, 0, "Finde den Höllenschlund"),
            new Task("ne_gate", Group.NETHER, 3, 7, "Öffne den Schlund der Hölle (%s/%s)"),
            new Task("ne_cathedral", Group.NETHER, 4, 0, "Begebe dich zum Kolosseum"),
            new Task("ne_servants", Group.NETHER, 4, 5, "Besiege die Teufel (%s/%s)"),
            new Task("ne_satan", Group.NETHER, 5, 0, "Besiege Satan"));

    public static Task byId(String id) {
        for (Task t : TASKS) if (t.id.equals(id)) return t;
        return null;
    }

    private static final TextColor INK = TextColor.color(0x2B2118);
    private static final TextColor BLOOD = TextColor.color(0x6B1A1A);
    private static final TextColor GILT = TextColor.color(0x8A6A1E);
    private static final TextColor FADED = TextColor.color(0x6E6255);
    private static final TextColor GOLD = TextColor.color(0xC9A227);

    private final SiteManager sites;
    private final CodexStore store;
    private final CustomItems items;
    private final Balance balance;
    private GateManager gates;
    private DimensionManager dims;
    private CathedralManager cathedrals;
    private de.patrick.forgottenruins.boss.BossManager bosses;
    private java.util.function.BiConsumer<Player, CodexPages.Gate> pageGranter;
    private int ticks;

    public CodexTasks(SiteManager sites, CodexStore store, CustomItems items, Balance balance) {
        this.sites = sites;
        this.store = store;
        this.items = items;
        this.balance = balance;
    }

    public void setBosses(de.patrick.forgottenruins.boss.BossManager bosses) {
        this.bosses = bosses;
    }

    /** Traegt alle Seiten einer Fundregel ins Buch ein (CodexManager.addGate). */
    public void setPageGranter(java.util.function.BiConsumer<Player, CodexPages.Gate> granter) {
        this.pageGranter = granter;
    }

    public void setWorlds(GateManager gates, DimensionManager dims, CathedralManager cathedrals) {
        this.gates = gates;
        this.dims = dims;
        this.cathedrals = cathedrals;
    }

    // =====================================================================
    // Takt: Funde erkennen, Aufgaben auswerten
    // =====================================================================

    public void tick() {
        if (++this.ticks % 20 != 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
            CodexStore.Entry e = this.store.get(p.getUniqueId());
            if (e == null) continue;                                      // noch kein Codex: kommt nach dem Betreten
            Advancements.grant(p, "ruins/root");
            detect(p, e);
            bossPages(p);
            evaluate(p, e, true);
        }
    }

    private void detect(Player p, CodexStore.Entry e) {
        Location l = p.getLocation();
        // Orte bis 12 Bloecke heran
        for (Site s : this.sites.sites()) {
            if (s.world() != l.getWorld() || !s.nearArea(l, FIND_RANGE, FIND_RANGE)) continue;
            Realm realm = s.realm();
            if (realm == Realm.OTHER || s.isOrchard()) continue;          // 0.48: Obstgarten zaehlt nicht als Friedhof
            Advancements.grant(p, findAdvancement(s.type, realm));
            if (realm == Realm.OVERWORLD && e.firstOverworld == null) {
                e.firstOverworld = s.type.name();
                this.store.markDirty();
            }
            if (realm == Realm.NETHER && e.firstNether == null) {
                e.firstNether = s.type.name();
                this.store.markDirty();
            }
        }
        // Statuen (Trophaeen) im Inventar
        for (ItemStack s : p.getInventory().getContents()) collect(p, e, s);
        collect(p, e, p.getItemOnCursor());
        // Tore, Dimensionen, Kathedralen
        if (this.gates != null) {
            for (DimensionKind k : DimensionKind.values()) {
                GateData d = this.gates.gate(k);
                if (d == null || !d.built || d.world == null || !d.world.equals(l.getWorld().getName())) continue;
                double dx = l.getX() - d.x, dz = l.getZ() - d.z;
                if (dx * dx + dz * dz <= GATE_RANGE * GATE_RANGE) this.store.addTo(e.flags, "gate:" + k.id());
            }
        }
        DimensionKind in = this.dims == null ? null : this.dims.kindOf(l.getWorld());
        if (in != null) {
            this.store.addTo(e.flags, "entered:" + in.id());
            CathedralManager.State st = this.cathedrals == null ? null : this.cathedrals.state(in);
            // Kathedrale: Vorplatz, Treppe und Bau (Mitte auf x 0, Fassade bei z 46, Vorplatz bis z 66)
            boolean there = in == DimensionKind.HELL
                    // Kolosseum (SH5): Ring, Vorplatz oder einer der drei Statuenwege
                    ? de.patrick.forgottenruins.dimension.ColosseumBuilder.footprint(l.getBlockX(), l.getBlockZ())
                    : Math.abs(l.getX()) <= 32 && l.getZ() >= -90 && l.getZ() <= 70;
            if (st != null && st.version > 0 && there) {
                this.store.addTo(e.flags, "cathedral:" + in.id());
            }
        }
    }

    /**
     * 0.44.1: Die Seiten zu Ophaniels bzw. Satans Belohnungen bekommt jeder, der den Sieg-Erfolg hat oder nach
     * dem Sieg die Arena betritt. Bereits eingetragene Seiten werden uebersprungen, daher jede Sekunde unbedenklich.
     */
    private void bossPages(Player p) {
        if (this.pageGranter == null) return;
        DimensionKind in = this.dims == null ? null : this.dims.kindOf(p.getWorld());
        for (DimensionKind k : DimensionKind.values()) {
            boolean won = Advancements.has(p, k == DimensionKind.HEAVEN ? "ruins/kill_ophaniel" : "ruins/kill_satan");
            if (!won && in == k && this.bosses != null && this.bosses.isDefeated(k) && this.cathedrals != null
                    && this.cathedrals.inArena(p.getLocation())) won = true;
            if (won) this.pageGranter.accept(p, k == DimensionKind.HEAVEN ? CodexPages.Gate.OPHANIEL_CHEST : CodexPages.Gate.SATAN_CHEST);
        }
    }

    public static String findAdvancement(SiteType type, Realm realm) {
        String t = switch (type) {
            case SHRINE -> "shrine";
            case GRAVEYARD -> "graveyard";
            case CHURCH -> "church";
            case MONASTERY -> "monastery";
        };
        return realm == Realm.NETHER ? "ruins/find_nether_" + t : "ruins/find_" + t;
    }

    private void collect(Player p, CodexStore.Entry e, ItemStack s) {
        CustomItems.TrophyData t = this.items.trophyData(s);
        if (t == null || t.variant() < 0 || t.variant() > 5) return;      // Michael/Behemoth (v10) zaehlen nicht
        boolean angel = t.kind() == StatueKind.ENGEL;
        if (!this.store.addTo(e.flags, (angel ? "engel:" : "teufel:") + t.variant())) return;
        Advancements.grant(p, angel ? "ruins/angel/" + ANGELS[t.variant()] : "ruins/devil/" + DEVILS[t.variant()]);
        if (count(e, angel ? "engel:" : "teufel:") >= 6) Advancements.grant(p, angel ? "ruins/angels" : "ruins/devils");
    }

    private static int count(CodexStore.Entry e, String prefix) {
        int n = 0;
        for (String f : e.flags) if (f.startsWith(prefix)) n++;
        return n;
    }

    // ----- Siege (Haken aus Kloster und Bosskampf) -----

    public void onMiniBoss(Site site, List<Player> players) {
        String adv = site.realm() == Realm.NETHER ? "ruins/kill_behemoth" : "ruins/kill_michael";
        for (Player p : players) if (p.getGameMode() != GameMode.SPECTATOR) Advancements.grant(p, adv);
    }

    public void onBossWin(DimensionKind kind, List<Player> players) {
        String adv = kind == DimensionKind.HEAVEN ? "ruins/kill_ophaniel" : "ruins/kill_satan";
        for (Player p : players) {
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            Advancements.grant(p, adv);
            if (this.store.get(p.getUniqueId()) != null) bossPages(p);           // sofort, nicht erst im naechsten Takt
        }
    }

    // =====================================================================
    // Bedingungen
    // =====================================================================

    private boolean did(CodexStore.Entry e, String task) {
        return e.tasksDone.contains(task);
    }

    /** Steht die Aufgabe im Buch? */
    public boolean visible(Player p, CodexStore.Entry e, Task t) {
        boolean start = did(e, "find_ruin");
        String fo = e.firstOverworld, fn = e.firstNether;
        return switch (t.id) {
            case "find_ruin" -> true;
            case "ow_shrine" -> start;
            case "ow_graveyard" -> did(e, "ow_shrine") || (start && "GRAVEYARD".equals(fo));
            case "ow_church" -> did(e, "ow_graveyard") || (start && "CHURCH".equals(fo));
            case "ow_monastery" -> did(e, "ow_church") || (start && "MONASTERY".equals(fo));
            case "ow_angels" -> count(e, "engel:") > 0;
            case "ow_michael" -> Advancements.has(p, "ruins/find_monastery");
            case "ow_stairs" -> Advancements.has(p, "ruins/kill_michael");
            case "ow_gate" -> did(e, "ow_stairs");
            case "ow_cathedral" -> e.flags.contains("entered:heaven");
            case "ow_servants" -> did(e, "ow_cathedral") || did(e, "ow_servants");
            case "ow_ophaniel" -> did(e, "ow_servants");
            case "ne_shrine" -> fn != null;
            case "ne_church" -> did(e, "ne_shrine") || "CHURCH".equals(fn);
            case "ne_monastery" -> did(e, "ne_church") || "MONASTERY".equals(fn);
            case "ne_devils" -> count(e, "teufel:") > 0;
            case "ne_behemoth" -> Advancements.has(p, "ruins/find_nether_monastery");
            case "ne_maw" -> Advancements.has(p, "ruins/kill_behemoth");
            case "ne_gate" -> did(e, "ne_maw");
            case "ne_cathedral" -> e.flags.contains("entered:hell");
            case "ne_servants" -> did(e, "ne_cathedral") || did(e, "ne_servants");
            case "ne_satan" -> did(e, "ne_servants");
            default -> false;
        };
    }

    /** Ist die Aufgabe erfuellt (unabhaengig davon, ob sie schon im Buch steht)? */
    private boolean fulfilled(Player p, CodexStore.Entry e, Task t) {
        return switch (t.id) {
            case "find_ruin" -> e.firstOverworld != null || e.firstNether != null || anyFind(p);
            case "ow_shrine" -> Advancements.has(p, "ruins/find_shrine");
            case "ow_graveyard" -> Advancements.has(p, "ruins/find_graveyard");
            case "ow_church" -> Advancements.has(p, "ruins/find_church");
            case "ow_monastery" -> Advancements.has(p, "ruins/find_monastery");
            case "ow_angels" -> Advancements.has(p, "ruins/angels");
            case "ow_michael" -> Advancements.has(p, "ruins/kill_michael");
            case "ow_stairs" -> e.flags.contains("gate:heaven");
            case "ow_gate" -> gateOpen(DimensionKind.HEAVEN);
            case "ow_cathedral" -> e.flags.contains("cathedral:heaven");
            case "ow_servants" -> doorsOpen(DimensionKind.HEAVEN);
            case "ow_ophaniel" -> Advancements.has(p, "ruins/kill_ophaniel");
            case "ne_shrine" -> Advancements.has(p, "ruins/find_nether_shrine");
            case "ne_church" -> Advancements.has(p, "ruins/find_nether_church");
            case "ne_monastery" -> Advancements.has(p, "ruins/find_nether_monastery");
            case "ne_devils" -> Advancements.has(p, "ruins/devils");
            case "ne_behemoth" -> Advancements.has(p, "ruins/kill_behemoth");
            case "ne_maw" -> e.flags.contains("gate:hell");
            case "ne_gate" -> gateOpen(DimensionKind.HELL);
            case "ne_cathedral" -> e.flags.contains("cathedral:hell");
            case "ne_servants" -> doorsOpen(DimensionKind.HELL);
            case "ne_satan" -> Advancements.has(p, "ruins/kill_satan");
            default -> false;
        };
    }

    private static boolean anyFind(Player p) {
        for (SiteType t : SiteType.values()) {
            if (Advancements.has(p, findAdvancement(t, Realm.OVERWORLD)) || Advancements.has(p, findAdvancement(t, Realm.NETHER))) return true;
        }
        return false;
    }

    /** Zaehlerstand fuer Aufgaben mit {@code goal}. */
    private int progress(CodexStore.Entry e, Task t) {
        int n = switch (t.id) {
            case "ow_angels" -> count(e, "engel:");
            case "ne_devils" -> count(e, "teufel:");
            case "ow_gate" -> gateFilled(DimensionKind.HEAVEN);
            case "ne_gate" -> gateFilled(DimensionKind.HELL);
            case "ow_servants" -> doorKills(DimensionKind.HEAVEN);
            case "ne_servants" -> doorKills(DimensionKind.HELL);
            default -> 0;
        };
        return Math.min(n, t.goal);
    }

    private boolean gateOpen(DimensionKind k) {
        GateData d = this.gates == null ? null : this.gates.gate(k);
        return d != null && (d.open || d.conquered);
    }

    private int gateFilled(DimensionKind k) {
        GateData d = this.gates == null ? null : this.gates.gate(k);
        if (d == null) return 0;
        return d.open || d.conquered ? 7 : d.filled();
    }

    /** Kathedralentore offen: nach den 5 Dienern (gemeinsam gezaehlt) oder weil der Boss schon besiegt ist. */
    private boolean doorsOpen(DimensionKind k) {
        CathedralManager.State st = this.cathedrals == null ? null : this.cathedrals.state(k);
        return st != null && st.version > 0 && !st.doorCells.isEmpty() && !st.doorsClosed;
    }

    private int doorKills(DimensionKind k) {
        if (doorsOpen(k)) return 5;
        CathedralManager.State st = this.cathedrals == null ? null : this.cathedrals.state(k);
        return st == null ? 0 : st.doorKills;
    }

    // =====================================================================
    // Auswerten: erfuellt merken, neue Aufgaben melden, XP auszahlen
    // =====================================================================

    public void evaluate(Player p, CodexStore.Entry e, boolean announce) {
        for (Task t : TASKS) {
            if (!did(e, t.id) && fulfilled(p, e, t)) this.store.addTo(e.tasksDone, t.id);
        }
        int fresh = 0;
        for (Task t : TASKS) {
            if (!visible(p, e, t)) continue;
            boolean done = did(e, t.id);
            if (this.store.addTo(e.tasksSeen, t.id) && !done && t != FIND_RUIN) fresh++;
            if (done && this.store.addTo(e.tasksPaid, t.id)) pay(p, t, announce);
        }
        if (fresh > 0 && announce) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.new_task", "Neue Aufgabe im Codex").color(GOLD));
            p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 0.8f);
        }
    }

    public int xpFor(Task t) {
        return (int) Math.round(this.balance.codexTaskXp * Math.pow(this.balance.codexTaskXpFactor, t.rank - 1));
    }

    private void pay(Player p, Task t, boolean announce) {
        int xp = xpFor(t);
        if (xp > 0) p.giveExp(xp);
        if (!announce) return;
        p.sendMessage(Component.translatable("message.forgotten_ruins.codex.task_done", "Aufgabe erfüllt: %s (+%s XP)",
                title(t, null).decoration(TextDecoration.ITALIC, true), Component.text(xp)).color(GOLD));
        p.playSound(p.getLocation(), "minecraft:entity.player.levelup", SoundCategory.PLAYERS, 0.6f, 1.2f);
    }

    private Component title(Task t, CodexStore.Entry e) {
        if (t.goal <= 0) return Component.translatable(t.key(), t.text);
        int n = e == null ? t.goal : progress(e, t);
        if (e != null && did(e, t.id)) n = t.goal;
        return Component.translatable(t.key(), t.text, Component.text(n), Component.text(t.goal));
    }

    // =====================================================================
    // Buchseiten
    // =====================================================================

    /** Zeilen einer Buchseite und Zeichen je Zeile (Schaetzung fuer den Umbruch). */
    private static final int PAGE_LINES = 14, LINE_CHARS = 18;

    /** Aufgabenseiten fuer das Buch: Start und Oberwelt, danach (sobald freigeschaltet) Nether. */
    public List<Component> pages(Player viewer, CodexStore.Entry e) {
        List<Component> out = new ArrayList<>();
        if (e == null) e = new CodexStore.Entry();
        Player p = viewer;
        Pager pager = new Pager(out, "codex.forgotten_ruins.tasks.heading", "Aufgaben");
        if (!did(e, FIND_RUIN.id)) {
            pager.task(FIND_RUIN, false, title(FIND_RUIN, e));
            pager.finish();
            return out;
        }
        pager.task(FIND_RUIN, true, title(FIND_RUIN, e));
        pager.blank();
        pager.sub("codex.forgotten_ruins.tasks.overworld", "Oberwelt");
        for (Task t : TASKS) {
            if (t.group != Group.OVERWORLD || p == null || !visible(p, e, t)) continue;
            pager.task(t, did(e, t.id), title(t, e));
        }
        pager.finish();
        if (e.firstNether != null) {
            Pager nether = new Pager(out, "codex.forgotten_ruins.tasks.nether", "Nether");
            for (Task t : TASKS) {
                if (t.group != Group.NETHER || p == null || !visible(p, e, t)) continue;
                nether.task(t, did(e, t.id), title(t, e));
            }
            nether.finish();
        }
        return out;
    }

    /** Fuellt Seiten mit Ueberschrift und Aufgaben; laeuft eine Seite voll, geht es auf der naechsten weiter. */
    private static final class Pager {
        private final List<Component> out;
        private final String headKey, headText;
        private TextComponent.Builder page;
        private int lines;

        Pager(List<Component> out, String headKey, String headText) {
            this.out = out;
            this.headKey = headKey;
            this.headText = headText;
            open();
        }

        private void open() {
            this.page = Component.text()
                    .append(Component.translatable(this.headKey, this.headText).color(BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                    .append(Component.text("─────────", GILT)).append(Component.newline());
            this.lines = 2;
        }

        void blank() {
            if (this.lines + 1 > PAGE_LINES) return;
            this.page.append(Component.newline());
            this.lines++;
        }

        void sub(String key, String text) {
            room(2);
            this.page.append(Component.translatable(key, text).color(FADED).decorate(TextDecoration.ITALIC)).append(Component.newline());
            this.lines++;
        }

        void task(Task t, boolean done, Component title) {
            int need = Math.max(1, (int) Math.ceil((t.text.length() + 3) / (double) LINE_CHARS));
            room(need);
            Component mark = Component.text(done ? "✔ " : "○ ", GILT);
            Component text = done ? title.color(FADED).decorate(TextDecoration.STRIKETHROUGH) : title.color(INK);
            this.page.append(mark).append(text).append(Component.newline());
            this.lines += need;
        }

        private void room(int need) {
            if (this.lines + need <= PAGE_LINES) return;
            this.out.add(this.page.build());
            open();
        }

        void finish() {
            this.out.add(this.page.build());
        }
    }
}
