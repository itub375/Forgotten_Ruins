package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantOptions;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ein Bosskampf in einer Kathedrale (Phase 6.4): Arena, Teilnehmer, Phasen, Wellen, Bossleiste, Scheitern und Sieg.
 * <pre>
 *  Ruhe ──(Spieler in der Arena)──► Countdown ──► Phase 1 ──(2/3 Leben)──► Welle 1 ──(alle Diener tot)──► Rueckkehr
 *   ▲                                               ──► Phase 2 ──(1/3)──► Welle 2 ──► Rueckkehr ──► Phase 3 ──► Sieg
 *   └──────────────(niemand mehr in der Arena: Gescheitert)──────────────────────────────────────────────┘
 * </pre>
 * Der Boss selbst ist bis Phase 6.5/6.6 ein Platzhalter: eine grosse Figur aus den Statuen-Modellen mit
 * Faehigkeiten der Diener, die je Phase freigeschaltet werden ({@link #placeholderAbilities}).
 */
public final class BossFight {

    public enum State { IDLE, COUNTDOWN, PHASE, WAVE, RETURNING, WON, BREAK, JUMP, INTRO }

    /** SH13 (0.52): so viele Wellen, bevor Satan vom Thron springt. */
    /** Hoechstzahl Satan-Wellen (Testbefehl); wie viele es wirklich sind, steht in {@code bosses.satan.waves.sizes}. */
    public static final int HELL_WAVES_MAX = 10;

    private final BossManager manager;
    private final DimensionKind kind;
    private final String group;

    private State state = State.IDLE;
    private int phase = 1;
    private int ticks;
    private int emptyTicks;
    private ArenaBoss boss;
    private double savedHealth;
    private int waveTotal;
    /** 0.53.1: Ticks seit Beginn der Rede vor dem Sprung; -1 = Satan springt schon (oder keine Rede). */
    private int preJump = -1;
    private final BossBar bar;
    private final Set<UUID> barViewers = new HashSet<>();
    private int age;
    /** SH14 (0.52): Satan auf dem Thron, solange die Wellen laufen (nur Hoelle). */
    private SatanThrone throne;
    /** SH13 (0.52): laufende Welle 1..6 (nur Hoelle). */
    private int wave;
    /** AR17–AR19 (0.64): Auftakt im Himmel (Gebet, Rede, Befehl); null ausserhalb. */
    private OphanielPrelude prelude;
    /** Ticks ohne Spieler, nachdem die Tore im Auftakt schon zu sind. */
    private int preludeEmpty;

    BossFight(BossManager manager, DimensionKind kind) {
        this.manager = manager;
        this.kind = kind;
        this.group = "fight:" + kind.id();
        this.bar = BossBar.bossBar(Component.text(title()), 1f,
                kind == DimensionKind.HEAVEN ? BossBar.Color.YELLOW : BossBar.Color.RED, BossBar.Overlay.NOTCHED_6);
        if (kind == DimensionKind.HELL) {
            // SH14: Satan jubelt und buht mit den Raengen, solange er auf dem Thron sitzt
            de.patrick.forgottenruins.dimension.SpectatorManager.reactionHook = cheer -> {
                if (this.throne != null) this.throne.react(cheer);
            };
        }
    }

    /** Paket A (0.78): Zahl der Satan-Wellen = Laenge von {@code bosses.satan.waves.sizes} (Standard 4). */
    public static int hellWaves() {
        List<Integer> sizes = de.patrick.forgottenruins.BalanceFile.root().getIntegerList("bosses.satan.waves.sizes");
        return sizes.isEmpty() ? 4 : Math.min(HELL_WAVES_MAX, sizes.size());
    }

    private boolean hell() {
        return this.kind == DimensionKind.HELL;
    }

    // =====================================================================
    // Namen
    // =====================================================================

    public String bossName() {
        return this.kind == DimensionKind.HEAVEN ? "Ophaniel" : "Satan";
    }

    public String bossTitle() {
        return this.kind == DimensionKind.HEAVEN ? "Wächter des Thronwagens" : "Herrscher der Unterwelt";
    }

    private String title() {
        return bossName() + ", " + bossTitle();
    }

    private TextColor color() {
        return this.kind == DimensionKind.HEAVEN ? TextColor.color(0xFFD86E) : TextColor.color(0xE0402A);
    }

    private StatueKind side() {
        return this.kind == DimensionKind.HEAVEN ? StatueKind.ENGEL : StatueKind.TEUFEL;
    }

    // =====================================================================
    // Arena
    // =====================================================================

    private World world() {
        return this.manager.dims().world(this.kind);
    }

    /** Spieler, die gerade am Kampf teilnehmen: im Ueberleben oder Abenteuer, am Leben, in der Arena. */
    public List<Player> participants() {
        List<Player> list = new ArrayList<>();
        World w = world();
        if (w == null) return list;
        long now = w.getFullTime();
        for (Player p : w.getPlayers()) {
            if (p.isDead() || (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE)) continue;
            if (this.manager.cathedrals().inArenaLoose(p.getLocation())) {   // 0.65.1: auch Kapellen und Tornischen
                this.lastSeen.put(p.getUniqueId(), now);
                list.add(p);
            } else if (this.state != State.IDLE) {
                // 0.81: kurz draussen (Rueckstoss, Sprung an der Mauer) wirft niemanden aus dem Kampf
                Long seen = this.lastSeen.get(p.getUniqueId());
                if (seen != null && now - seen >= 0 && now - seen <= GRACE_TICKS) list.add(p);
            }
        }
        return list;
    }

    /** 0.81: so lange zaehlt ein Spieler nach dem Verlassen der Arena noch als Teilnehmer. */
    private static final long GRACE_TICKS = 60;
    private final java.util.Map<java.util.UUID, Long> lastSeen = new java.util.HashMap<>();

    /** Mitte der Arena auf Bodenhoehe. */
    Location center() {
        return this.manager.cathedrals().arenaCenter(this.kind);
    }

    /**
     * 0.82.2: geometrische Mitte des Arenabodens. In der Hoelle liegt sie am Lavaloch (0, 0) – {@link #center()} ist dort
     * der Platz vor dem Thron (z = -10) und taugt nicht als Mitte fuer Verteilungen.
     */
    Location floorCenter() {
        Location c = center();
        if (c == null || this.kind != DimensionKind.HELL) return c;
        return new Location(c.getWorld(), 0.5, c.getY(), 0.5);
    }

    /** Liegt diese Stelle in der Arena? */
    boolean contains(Location l) {
        return this.manager.cathedrals().inArena(l);
    }

    BossManager manager() {
        return this.manager;
    }

    /** Freie Stelle fuer die Fuesse in der Arena nahe (x, z), Boden bis 6 Bloecke ueber dem Arena-Boden. */
    Location standable(World w, double x, double z, int floor) {
        if (!de.patrick.forgottenruins.dimension.CathedralManager.arenaContains(this.kind, x - 0.5, z - 0.5)) return null;
        for (int dy = 0; dy <= de.patrick.forgottenruins.dimension.CathedralManager.arenaRise(this.kind); dy++) {
            Block feet = w.getBlockAt((int) Math.floor(x), floor + dy, (int) Math.floor(z));
            if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                    && feet.getRelative(0, 2, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable()) {
                return feet.getLocation().add(0.5, 0, 0.5);
            }
        }
        return null;
    }

    /**
     * 0.52.2: Zufaellige freie Stelle in der Arena mit Abstand zum Rand ({@code servants.devil.arena.wander-margin},
     * 6 Bloecke) – fuer Teufel ohne Ziel.
     */
    Location wanderSpot() {
        Location c = floorCenter();   // 0.82.2: vorher vor dem Thron -> Sueden nie erreicht
        if (c == null) return null;
        double m = de.patrick.forgottenruins.BalanceFile.d("servants.devil.arena.wander-margin", 6);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 40; i++) {
            double x = c.getX() + r.nextDouble(-45, 45), z = c.getZ() + r.nextDouble(-30, 30);
            boolean inner = true;
            for (double[] d : new double[][] {{m, 0}, {-m, 0}, {0, m}, {0, -m}, {m * 0.7, m * 0.7}, {-m * 0.7, m * 0.7},
                    {m * 0.7, -m * 0.7}, {-m * 0.7, -m * 0.7}}) {
                if (!de.patrick.forgottenruins.dimension.CathedralManager.arenaContains(this.kind, x + d[0] - 0.5, z + d[1] - 0.5)) {
                    inner = false;
                    break;
                }
            }
            if (!inner) continue;
            Location l = standable(c.getWorld(), x, z, c.getBlockY());
            if (l != null) return l;
        }
        return null;
    }

    /**
     * AR17 (0.64): Platz direkt vor dem Altar (Bauplan z {@code bosses.ophaniel.intro.altar-z}, Standard -57, dann nach
     * Sueden bis zum normalen Erscheinungsort), auf den Stufen, falls welche da sind.
     */
    Location altarSpot() {
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null) return null;
        World w = c.getWorld();
        int from = (int) Math.round(de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.intro.altar-z", -57));
        for (int z = from; z <= c.getBlockZ() - 8; z++) {
            Location l = standable(w, 0.5, z + 0.5, c.getBlockY());
            if (l != null) return l;
        }
        return bossSpot();
    }

    /** Erscheinungsort des Bosses: im Chor vor der Apsis, sonst die Arena-Mitte. */
    private Location bossSpot() {
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null) return null;
        World w = c.getWorld();
        int floor = c.getBlockY();
        for (int dz = 8; dz >= 0; dz--) {
            Location l = standable(w, 0.5, c.getZ() - dz, floor);
            if (l != null) {
                l.setYaw(0f);                                          // Blick nach Sueden, ins Langhaus
                return l;
            }
        }
        return c;
    }

    /**
     * 0.29.6: Plaetze fuer eine Welle in zwei Reihen links und rechts entlang der Haupthalle des Chors (zwischen
     * Bodenband und Chorgestuehl), gleichmaessig verteilt, abwechselnd links und rechts. Blick zur Mitte.
     * Ist eine Stelle verstellt, wird ein Block daneben genommen; fehlende Plaetze fuellt randomSpot.
     */
    List<Location> lineSpots(int n) {
        List<Location> out = new ArrayList<>();
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null || n <= 0) return out;
        World w = c.getWorld();
        int floor = c.getBlockY();
        BossConfig cfg = this.manager.config();
        // Kolosseum: zwei Reihen links und rechts des Lavalochs
        boolean hell = this.kind == DimensionKind.HELL;
        double lineX = hell ? de.patrick.forgottenruins.BalanceFile.d("bosses.satan.wave-lines.x", 24) : cfg.lineX;
        double lineZFrom = hell ? de.patrick.forgottenruins.BalanceFile.d("bosses.satan.wave-lines.z-from", -14) : cfg.lineZFrom;
        double lineZTo = hell ? de.patrick.forgottenruins.BalanceFile.d("bosses.satan.wave-lines.z-to", 14) : cfg.lineZTo;
        int left = (n + 1) / 2, right = n / 2;
        List<List<Location>> sides = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            int count = side < 0 ? left : right;
            List<Location> row = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double z = count == 1 ? (lineZFrom + lineZTo) / 2.0
                        : lineZFrom + (lineZTo - lineZFrom) * i / (count - 1.0);
                Location l = null;
                outer:
                for (int dx : new int[] {0, -1, 1, -2}) {
                    for (int dz : new int[] {0, 1, -1, 2, -2}) {
                        l = standable(w, side * (lineX + dx) + 0.5, Math.floor(z) + dz + 0.5, floor);
                        if (l != null) break outer;
                    }
                }
                if (l == null) continue;
                l.setYaw(side < 0 ? -90f : 90f);                       // zur Mitte der Halle
                row.add(l);
            }
            sides.add(row);
        }
        for (int i = 0; i < Math.max(sides.get(0).size(), sides.get(1).size()); i++) {
            if (i < sides.get(0).size()) out.add(sides.get(0).get(i));
            if (i < sides.get(1).size()) out.add(sides.get(1).get(i));
        }
        return out;
    }

    /**
     * Paket B (0.80): Plaetze fuer eine Himmelswelle im Kreis um das goldene Viereck der Vierung (statt in zwei Reihen
     * vorn im Chor). Erster Ring auf {@code bosses.wave-ring.radius} (Standard 9 = aeussere Linie der Windrose), passen
     * nicht alle drauf, folgen weitere Ringe {@code ring-step} Bloecke weiter aussen. Gleichmaessig verteilt, Blick zur
     * Mitte. Verstellte Stellen werden ein Stueck nach aussen bzw. innen verschoben.
     */
    List<Location> ringSpots(int n) {
        List<Location> out = new ArrayList<>();
        Location gold = goldSpot();
        if (gold == null || n <= 0) return out;
        World w = gold.getWorld();
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        int floor = c != null ? c.getBlockY() : gold.getBlockY();
        double radius = de.patrick.forgottenruins.BalanceFile.d("bosses.wave-ring.radius", 9);
        double step = de.patrick.forgottenruins.BalanceFile.d("bosses.wave-ring.ring-step", 3);
        double gap = Math.max(1.5, de.patrick.forgottenruins.BalanceFile.d("bosses.wave-ring.spacing", 2.5));
        double offset = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        int left = n;
        for (int ring = 0; left > 0 && ring < 4; ring++) {
            double r = radius + ring * step;
            int fits = Math.max(4, (int) Math.floor(2 * Math.PI * r / gap));
            int here = Math.min(left, fits);
            for (int i = 0; i < here; i++) {
                double a = offset + ring * 0.37 + 2 * Math.PI * i / here;
                Location l = null;
                for (double dr : new double[] {0, 1, -1, 2, -2}) {
                    l = standable(w, gold.getX() + Math.cos(a) * (r + dr), gold.getZ() + Math.sin(a) * (r + dr), floor);
                    if (l != null) break;
                }
                if (l == null) continue;
                // zur Mitte schauen
                l.setYaw((float) Math.toDegrees(Math.atan2(-(gold.getX() - l.getX()), gold.getZ() - l.getZ())));
                out.add(l);
            }
            left -= here;
        }
        return out;
    }

    /** Zufaellige Stelle in der Arena, 5..15 Bloecke von der Mitte, nicht direkt neben einem Spieler. */
    Location randomSpot(List<Player> players) {
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null) return null;
        World w = c.getWorld();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 40; attempt++) {
            double a = r.nextDouble() * Math.PI * 2;
            double rad = 5 + r.nextDouble() * 10;
            Location l = standable(w, c.getX() + Math.cos(a) * rad, c.getZ() + Math.sin(a) * rad * 1.6, c.getBlockY());
            if (l == null) continue;
            boolean close = false;
            for (Player p : players) if (p.getLocation().distanceSquared(l) < 16) close = true;
            if (!close) return l;
        }
        return bossSpot();
    }

    // =====================================================================
    // Tick
    // =====================================================================

    void tick() {
        this.age++;
        tickShake();
        if (this.wreck != null) this.wreck.tick();                   // 0.68: fliegende Brocken in der Arena
        if (world() == null || this.manager.cathedrals().arenaCenter(this.kind) == null) return;
        List<Player> players = participants();
        switch (this.state) {
            case IDLE -> {
                // AR17 (0.64): das Gebet steht schon, bevor man die Kathedrale betritt (keine Figuren, die auftauchen)
                if (!hell() && OphanielPrelude.enabled() && !this.manager.isDefeated(this.kind)
                        && !this.manager.cathedrals().building(this.kind) && this.age % 20 == 0 && !nearby().isEmpty()
                        && startPrelude()) {
                    return;
                }
                if (!this.manager.isDefeated(this.kind) && !players.isEmpty() && !this.manager.cathedrals().building(this.kind)
                        && !(this.kind == de.patrick.forgottenruins.dimension.DimensionKind.HELL && SatanShow.active())) {   // SH11: Vorführung läuft
                    this.state = State.COUNTDOWN;
                    this.ticks = this.manager.config().startDelayTicks;
                    if (hell()) {
                        ensureThrone();                             // SH14: Satan erscheint auf dem Thron
                        if (de.patrick.forgottenruins.BalanceFile.b("bosses.satan.intro.enabled", true)) {
                            this.state = State.INTRO;               // 0.52.2: erst Jubel, Stille, Satans Worte
                            this.ticks = 0;
                            de.patrick.forgottenruins.dimension.SpectatorManager.cheerNow();
                        }
                    }
                    if (!hell() && OphanielPrelude.enabled() && startPrelude()) return;   // AR17: erst das Gebet
                    for (Player p : players) {
                        p.playSound(p.getLocation(), "minecraft:block.bell.resonate", SoundCategory.HOSTILE, 1.0f, 0.5f);
                    }
                }
            }
            case INTRO -> {
                if (!hell()) {
                    tickPrelude(players);
                    return;
                }
                if (players.isEmpty()) {
                    this.state = State.IDLE;
                    removeThrone();
                    de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
                    return;
                }
                if (this.throne != null) this.throne.tick(players, false);
                tickIntro();
            }
            case COUNTDOWN -> {
                if (players.isEmpty()) {
                    this.state = State.IDLE;
                    removeThrone();
                    return;
                }
                if (this.throne != null) this.throne.tick(players, false);
                if (this.ticks % 20 == 0) {
                    for (Player p : players) {
                        p.sendActionBar(Component.text((hell() ? "Die Gitter des Kolosseums schließen sich … "
                                : "Die Tore der Kathedrale schließen sich … ") + Math.max(1, this.ticks / 20), color()));
                        p.playSound(p.getLocation(), "minecraft:block.note_block.basedrum", SoundCategory.HOSTILE, 1.0f, 0.5f);
                    }
                }
                if (--this.ticks <= 0) begin();
            }
            case PHASE, WAVE, RETURNING, BREAK, JUMP -> {
                if (players.isEmpty() && !dying()) {                      // TP9: der Tod laeuft immer zu Ende
                    if (++this.emptyTicks >= this.manager.config().failGraceTicks) fail(true);
                    else updateBar();
                    return;
                }
                this.emptyTicks = 0;
                if (!hell() && this.age % 10 == 0) this.music.tick(players);     // 0.65: Kampfmusik
                if (hell()) tickHell(players);
                else if (this.state == State.PHASE) tickPhase();
                else if (this.state == State.WAVE) tickWave();
                else if (this.entrance > 0) tickEntrance(players);          // 0.65: Auftritt zu Phase 2/3
                else if (--this.ticks <= 0) returnBoss();
            }
            case WON -> {
                if (--this.ticks <= 0) {
                    hideBar();
                    this.state = State.IDLE;
                }
            }
        }
        if (this.age % 10 == 0) updateViewers();
    }

    private void tickPhase() {
        if (this.boss == null || !this.boss.body().isValid()) {     // verschwunden (z. B. Chunk entladen): neu aufstellen
            if (this.boss != null) this.boss.remove();                 // 0.53: Reste (Figur, Magma-Risse) aufraeumen
            spawnBoss(hell() ? landingSpot() : bossSpot(), this.savedHealth);
            return;
        }
        this.savedHealth = this.boss.body().getHealth();
        this.boss.tick(participants());
        updateBar();
    }

    private void tickWave() {
        int left = this.manager.servants().count(this.group);
        updateBar();
        if (left > 0) return;
        this.state = State.RETURNING;
        this.ticks = this.manager.config().returnDelayTicks;
        if (!hell() && this.phase < 3 && de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.entrances.enabled", true)) {
            startEntrance();                                          // 0.65 (Wunsch 9/10)
        }
        for (Player p : participants()) {
            p.sendActionBar(Component.text("Die Welle ist besiegt. " + bossName() + " kehrt zurück …", color()));
            p.playSound(p.getLocation(), this.kind == DimensionKind.HEAVEN ? "minecraft:block.beacon.power_select"
                    : "minecraft:entity.ghast.warn", SoundCategory.HOSTILE, 1.2f, 0.6f);
        }
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    /** Kampf beginnt: Tor zu, Boss erscheint, Phase 1. */
    public void begin() {
        if (hell()) {
            beginHell();
            return;
        }
        this.manager.cathedrals().setGate(this.kind, true);
        this.phase = 1;
        this.emptyTicks = 0;
        this.state = State.PHASE;
        OphanielPrelude pre = this.prelude;
        this.prelude = null;
        if (pre != null && pre.stage() == OphanielPrelude.Stage.DONE) {
            // AR19: Ophaniel steht schon da (Hand erhoben), die Bank-Engel greifen an
            pre.releaseAngels(participants());
            pre.removeFigure();
            this.quietSpawn = true;
            spawnBoss(pre.location(), maxHealth());
            this.quietSpawn = false;
        } else {
            if (pre != null) pre.remove();                           // /fr boss start mitten im Auftakt
            spawnBoss(bossSpot(), maxHealth());
        }
        fillPosts(0);                                                 // AR5: Abschnitt 1 = Phase 1
        this.music.play(1, participants());                           // 0.65 (laeuft meist schon seit dem Betreten)
        postFlash();                                                  // AR19: die Posten-Engel erscheinen sichtbar
        Title t = Title.title(Component.text(bossName(), color()), Component.text(bossTitle(), NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(2500), Duration.ofMillis(800)));
        for (Player p : participants()) {
            p.showTitle(t);
            p.playSound(p.getLocation(), this.kind == DimensionKind.HEAVEN ? "minecraft:block.bell.use" : "minecraft:entity.wither.spawn",
                    SoundCategory.HOSTILE, this.kind == DimensionKind.HEAVEN ? 2.0f : 0.8f, 0.5f);
        }
        updateViewers();
        updateBar();
    }

    private void spawnBoss(Location at, double health) {
        if (at == null) return;
        BossConfig.Side side = this.manager.config().side(this.kind);
        String nameKey = "entity.forgotten_ruins.boss." + bossName().toLowerCase(java.util.Locale.ROOT);
        if (this.kind == DimensionKind.HEAVEN) {
            // AR13 (0.62): Phase 1 Mensch, Phase 2 Loewe, Phase 3 Engel (Ringe)
            OphanielForm.Shape shape = OphanielForm.shapeFor(this.phase);
            ArenaBoss form = shape == null ? null : OphanielForm.create(this, shape, at, maxHealth(), health, this.manager.keyBoss,
                    this.manager.servants().models(), this.manager.servants().itemFlip(), nameKey, this.quietSpawn);
            if (shape != null && form == null) {
                this.manager.plugin().getLogger().warning("Ophaniel: Gestalt " + shape.id + " fehlt in statues.json – nehme die Ringe.");
            }
            this.boss = form != null ? form : new OphanielBoss(this, this.manager.config(), at, maxHealth(), health, nameKey,
                    this.assembleNext);
            this.assembleNext = 0;
        } else {
            MichaelFigure fig = SatanFigure.create(this.manager.servants().models(), modelScale());
            if (fig != null) {                                        // SH15 (0.52): neue Figur, einfacher Kampf
                fig.spawn(at, at.getYaw(), SatanFigure.pose("bereit"), this.manager.servants().itemFlip());
                fig.partVisible(SatanFigure.TNT_PART, false);
                this.boss = new SatanGiant(this, fig, this.manager.servants().itemFlip(), at, at.getYaw(), side.health(), health,
                        this.manager.keyBoss);
                this.savedHealth = this.boss.body().getHealth();
                return;
            }
            // 0.53: der alte SatanBoss (Codex-Gigas-Figur) ist weg; ohne Modell bleibt der Platzhalter aus 6.4
            this.manager.plugin().getLogger().warning("Satan: Modell (SH11) fehlt in statues.json – nehme den Platzhalter.");
            ServantOptions opts = new ServantOptions(side.scale(), side.health(), 96, placeholderAbilities(this.phase),
                    this.manager.config().pause(this.phase), side.damageMultiplier(), side.radiusFactor(), side.experience(),
                    nameKey, true);
            Servant s = this.manager.servants().spawn(at, side(), 0, null, "boss:" + this.kind.id(), opts);
            s.body().getPersistentDataContainer().set(this.manager.keyBoss, org.bukkit.persistence.PersistentDataType.STRING, this.kind.id());
            this.boss = new ServantBoss(s, this.manager.servants(), this.kind);
            this.boss.body().setHealth(Math.max(1, Math.min(side.health(), health)));
        }
        this.savedHealth = this.boss.body().getHealth();
        tune();
    }

    /** Angriffe, Pause und Tempo der aktuellen Phase. */
    private void tune() {
        if (this.boss == null) return;
        this.boss.setPhase(this.phase, this.manager.config().pause(this.phase), this.manager.config().speed(this.phase));
    }

    /**
     * Platzhalter bis 6.5/6.6: Faehigkeiten der Diener, je Phase mehr. Was einmal freigeschaltet ist, bleibt.
     * Die erste bestimmt die Bewegung (Ophaniel haelt Abstand, Satan drängt heran).
     */
    static List<Servant.Ability> placeholderAbilities(int phase, DimensionKind kind) {
        // Satan-Platzhalter; der Himmels-Zweig wird seit 6.5 nicht mehr gebraucht (Ophaniel)
        if (kind == DimensionKind.HEAVEN) {
            return phase <= 1 ? List.of(Servant.Ability.LIGHT_BALLS, Servant.Ability.SHOCKWAVE)
                    : List.of(Servant.Ability.LIGHT_BALLS, Servant.Ability.SHOCKWAVE, Servant.Ability.SWORD);
        }
        return phase <= 1 ? List.of(Servant.Ability.CLAWS)
                : phase == 2 ? List.of(Servant.Ability.CLAWS, Servant.Ability.FIRE_TRAIL)
                : List.of(Servant.Ability.CLAWS, Servant.Ability.FIRE_TRAIL, Servant.Ability.FIRE_RING);
    }

    private List<Servant.Ability> placeholderAbilities(int phase) {
        return placeholderAbilities(phase, this.kind);
    }

    /**
     * 0.63.1: Leben je Phase. Im Himmel eigene Werte je Gestalt ({@code bosses.ophaniel.phase-health}, Standard
     * Mensch 100, Loewe 250, Engel 350), sonst je ein Drittel des Lebens.
     */
    double phaseHealth(int phase) {
        int p = Math.max(1, Math.min(3, phase));
        if (this.kind == DimensionKind.HEAVEN) {
            List<Double> list = de.patrick.forgottenruins.BalanceFile.root().getDoubleList("bosses.ophaniel.phase-health");
            double[] def = {100, 250, 350};
            return list.size() >= p && list.get(p - 1) > 0 ? list.get(p - 1) : def[p - 1];
        }
        return this.manager.config().side(this.kind).health() / 3.0;
    }

    /** Gesamtleben (Summe aller Phasen). */
    double maxHealth() {
        if (this.kind == DimensionKind.HEAVEN) return phaseHealth(1) + phaseHealth(2) + phaseHealth(3);
        return this.manager.config().side(this.kind).health();
    }

    /** Leben zu Beginn einer Phase. */
    double phaseStart(int phase) {
        double h = maxHealth();
        for (int i = 1; i < phase; i++) h -= phaseHealth(i);
        return h;
    }

    /** Grenze, ab der die Welle nach dieser Phase beginnt (= Beginn der naechsten Phase). */
    double threshold(int phase) {
        return phaseStart(phase + 1);
    }

    /**
     * Schaden am Boss: Reicht er bis zur Grenze der Phase, verschwindet der Boss genau dort und die Welle beginnt.
     * @return true, wenn der Treffer abgefangen wurde (dann kein normaler Schaden)
     */
    boolean onBossDamage(double finalDamage) {
        if (hell()) return false;                                     // Paket A: Satans Phasen regelt SatanGiant.onHit
        if (this.state != State.PHASE || this.phase >= 3 || this.boss == null) return false;
        double t = threshold(this.phase);
        if (this.boss.body().getHealth() - finalDamage > t) return false;
        this.boss.body().setHealth(Math.max(1, t));
        startWave();
        return true;
    }

    /**
     * Figuren fuer Engel bzw. Teufel am Boden: jede Art gleich oft, gemischt. Im Himmel ohne Uriel und Gabriel (AR3: die
     * stehen nur auf Balkonen und der Empore).
     */
    List<Integer> groundFigures(int n) {
        List<Integer> pool = new ArrayList<>(this.manager.servants().figurePool("bosses.wave-figures", side()));
        if (this.kind == DimensionKind.HEAVEN && pool.size() > 2) {
            pool.removeIf(v -> v == postFigure("balcony") || v == postFigure("choir"));
        }
        List<Integer> figures = new ArrayList<>();
        // 0.82: mit Mischung (bosses.wave-mix): Gewichte und Hoechstzahl je Welle
        if (de.patrick.forgottenruins.BalanceFile.root().isConfigurationSection(MIX_HEAVEN) && !pool.isEmpty()) {
            List<Integer> mixed = this.manager.servants().mixFigures(MIX_HEAVEN, "bosses.wave-figures", side(), n,
                    Math.max(1, Math.min(2, this.phase)), null);
            for (int v : mixed) figures.add(pool.contains(v) ? v : pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
            return figures;
        }
        while (figures.size() < n && !pool.isEmpty()) {
            List<Integer> round = new ArrayList<>(pool);
            java.util.Collections.shuffle(round);
            for (int v : round) if (figures.size() < n) figures.add(v);
        }
        java.util.Collections.shuffle(figures);
        return figures;
    }

    /** Boss verschwindet (unverwundbar), Diener erscheinen. */
    public void startWave() {
        if (this.boss != null && this.boss.body().isValid()) {
            this.savedHealth = Math.min(this.boss.body().getHealth(), threshold(this.phase));
            this.boss.vanish();
        } else {
            this.savedHealth = threshold(this.phase);
        }
        this.boss = null;
        List<Player> players = participants();
        int wave = Math.max(1, Math.min(2, this.phase));
        BossConfig cfg = this.manager.config();
        int n = heavenWaveSize(wave, players.size());   // 0.83: Grundzahl x (1 + Faktor x weitere Spieler), gerundet
        // 0.29.6: jede Art gleich oft (Welle 1: 6 = je einer, Welle 2: 12 = je zwei), gemischt auf die Plaetze
        List<Integer> figures = groundFigures(n);
        // Paket B (0.80): im Himmel im Kreis um das goldene Viereck (bosses.wave-ring), sonst in zwei Reihen (bosses.wave-lines)
        List<Location> spots = this.kind == DimensionKind.HEAVEN
                && de.patrick.forgottenruins.BalanceFile.b("bosses.wave-ring.enabled", true) ? ringSpots(n) : lineSpots(n);
        this.waveTotal = 0;
        for (int i = 0; i < n; i++) {
            Location at = i < spots.size() ? spots.get(i) : randomSpot(players);
            if (at == null) continue;
            Player target = players.isEmpty() ? null : players.get(i % players.size());
            this.manager.servants().spawn(at, side(), figures.get(i), target, this.group);
            this.waveTotal++;
        }
        this.state = State.WAVE;
        fillPosts(2 * wave - 1);                                      // AR5: Welle 1 = Abschnitt 2, Welle 2 = Abschnitt 4
        for (Player p : players) {
            p.showTitle(Title.title(Component.empty(), Component.text("Welle " + wave + ": " + this.waveTotal + " Diener", color()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(500))));
        }
        updateBar();
    }

    /** Nach der Welle: Boss kehrt mit dem Leben zurueck, mit dem er verschwunden ist, und schlaegt mit Wucht auf. */
    private void returnBoss() {
        this.phase = Math.min(3, this.phase + 1);
        this.state = State.PHASE;
        List<Player> players = participants();
        spawnBoss(randomSpot(players), this.savedHealth);
        if (this.boss != null) this.boss.slam(this.manager.config().returnSlamFactor);
        fillPosts(2 * (this.phase - 1));                              // AR5: Phase 2 = Abschnitt 3, Phase 3 = Abschnitt 5
        if (!hell()) this.music.play(this.phase, players);
        for (Player p : players) {
            p.showTitle(Title.title(Component.empty(), Component.text("Phase " + this.phase, color()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1400), Duration.ofMillis(500))));
        }
        updateBar();
    }

    /** Kampf gescheitert: Boss weg (beim naechsten Mal wieder voll), Diener weg, Tor auf, Portal in der Oberwelt aus. */
    public void fail(boolean closePortal) {
        this.lab = false;                                             // 0.84 Labor endet mit dem Kampf
        if (this.test) closePortal = false;                         // G1: Testkampf schliesst nie das echte Portal
        this.test = false;
        if (this.boss != null) this.boss.remove();
        this.boss = null;
        restoreDamage();                                              // AR21 (0.63): Niederlage -> Einrichtung repariert
        removePrelude();
        endShow();
        this.manager.servants().removeGroup(this.group);
        this.manager.servants().removeGroup("boss:" + this.kind.id());
        this.manager.servants().removeGroup(SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id()));
        clearPosts();
        removeThrone();
        this.wave = 0;
        this.preJump = -1;
        if (hell()) de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
        boolean wasActive = this.state != State.IDLE && this.state != State.WON;
        this.state = State.IDLE;
        this.phase = 1;
        this.emptyTicks = 0;
        hideBar();
        this.manager.cathedrals().setGate(this.kind, false);
        if (closePortal && wasActive) {
            // 0.48: Die Torstatuen zerfallen nicht mehr; das Tor bleibt offen, man kann es erneut versuchen.
            // Mit gates.crumble-on-defeat: true (config.yml) wieder wie frueher: Portal erlischt, Statuen zerfallen.
            boolean crumble = this.manager.plugin().getConfig().getBoolean("gates.crumble-on-defeat", false);
            if (crumble) this.manager.gates().close(this.kind, true, false);
            // H5/H6: Niederlage -> Kathedralentore zu, die Zaehlung der Diener beginnt neu
            if (de.patrick.forgottenruins.dimension.CathedralManager.doorsEnabled(this.kind)) {
                this.manager.cathedrals().setDoors(this.kind, true, true);
            }
            World w = world();
            if (w != null) {
                String msg = crumble ? "Das Tor in der Oberwelt ist erloschen." : (this.kind == DimensionKind.HELL ? "Die Tore des Kolosseums haben sich wieder geschlossen." : "Die Tore der Kathedrale haben sich wieder geschlossen.");
                for (Player p : w.getPlayers()) {
                    p.sendMessage(Component.text("Der Kampf gegen " + bossName() + " ist verloren. " + msg, color()));
                }
            }
        }
    }

    /** Boss besiegt: Truhe am Todesort, Tor auf, Portal fuer immer offen, Boss erscheint nie wieder. */
    void win(Location at) {
        if (this.boss != null) this.boss.remove();
        this.boss = null;
        if (this.damage != null) {                                    // AR21 (0.63): nach dem Sieg bleiben die Schaeden
            this.damage.quiet(false);
            // 0.67.4: nach Ophaniels Tod im Testkampf bleibt die Zerstoerung zum Ansehen (/fr boss reparieren)
            if (!this.test) this.damage.forget();
            else if (this.remnantAt == null) this.damage.restore();
            // Testkampf mit Ophaniels Tod: Schaeden bleiben gemerkt, /fr boss reparieren stellt sie wieder her
        }
        if (this.wreck != null) {                                     // 0.68: nach dem Sieg bleibt die Arena zerstoert
            if (!this.test) this.wreck.forget();
            else if (this.clubRemnant == null) this.wreck.restore();
            // Testkampf mit Satans Tod: Schaeden bleiben gemerkt, /fr boss reparieren stellt sie wieder her
        }
        this.manager.servants().removeGroup(this.group);
        this.manager.servants().removeGroup(SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id()));
        removePrelude();
        endShow();
        clearPosts();
        removeThrone();
        this.preJump = -1;
        this.state = State.WON;
        this.ticks = 100;
        if (this.test) {                                            // G1: Testsieg zaehlt nicht (keine Truhe, Tor bleibt wie es ist)
            this.test = false;
            if (this.remnantAt != null) {                             // TP9: Ring zum Ansehen, leer, verschwindet nach 2 min
                placeRing(this.remnantAt, true);
                this.remnantAt = null;
            }
            if (this.clubRemnant != null) {                           // TP8: Keule zum Ansehen, leer, verschwindet nach 2 min
                placeClub(this.clubRemnant, true);
                this.clubRemnant = null;
            }
            this.manager.cathedrals().setGate(this.kind, false);
            this.bar.progress(0f);
            this.bar.name(Component.text(bossName() + " besiegt (Test)", color()));
            for (Player p : at.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(at) < 96 * 96) {
                    p.sendMessage(Component.text("Testkampf gewonnen: keine Belohnung, " + bossName() + " gilt nicht als besiegt.", color()));
                }
            }
            return;
        }
        this.manager.setDefeated(this.kind, true);
        this.manager.cathedrals().setGate(this.kind, false);
        if (this.manager.cathedrals().doorsClosed(this.kind)) this.manager.cathedrals().setDoors(this.kind, false, true);
        this.manager.gates().conquer(this.kind);
        placeRewardChest(at);
        this.bar.progress(0f);
        this.bar.name(Component.text(bossName() + " ist besiegt", color()));
        Title t = Title.title(Component.text(bossName() + " ist besiegt", color()), Component.text("Das Tor bleibt für immer offen", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(3000), Duration.ofMillis(1000)));
        World w = at.getWorld();
        List<Player> winners = new java.util.ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(at) <= this.manager.config().barRange * this.manager.config().barRange) winners.add(p);
        }
        if (this.manager.onWin != null) this.manager.onWin.accept(this.kind, winners);      // CO3 (0.44): Erfolg fuer alle in Reichweite
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(at) > this.manager.config().barRange * this.manager.config().barRange) continue;
            p.showTitle(t);
            p.playSound(p.getLocation(), "minecraft:ui.toast.challenge_complete", SoundCategory.MASTER, 1.0f, 1.0f);
        }
        w.spawnParticle(this.kind == DimensionKind.HEAVEN ? Particle.END_ROD : Particle.FLAME, at.clone().add(0, 1.5, 0), 120, 1.5, 2.0, 1.5, 0.1);
    }

    // =====================================================================
    // TP9 (0.67): Ophaniels Tod, Ring als Beutetruhe
    // =====================================================================

    /** Goldenes Viereck des laufenden Todes (gesetzt, wenn die Animation fertig ist). */
    private Location remnantAt;

    /** Laeuft gerade Ophaniels Todesablauf? */
    public boolean dying() {
        return this.boss instanceof OphanielBoss o && o.dying() || this.boss instanceof SatanGiant g && g.dying();
    }

    /** Letzter Treffer gegen Ophaniel (Phase 3): Todesablauf statt Sofortsieg. */
    public boolean startDeath() {
        if (this.boss instanceof SatanGiant g) return startSatanDeath(g);
        if (!(this.boss instanceof OphanielBoss o) || o.dying() || this.state != State.PHASE) return false;
        Location gold = goldSpot();
        if (gold == null) gold = bossSpot();
        if (gold == null) return false;
        List<Player> players = participants();
        this.music.stop();
        removePrelude();
        for (Servant s : allies()) {                                  // die Engel vergehen mit ihm
            if (s.body().isValid()) s.body().getWorld().spawnParticle(Particle.END_ROD, s.body().getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.05);
        }
        this.manager.servants().removeGroup(this.group);
        clearPosts();                                                 // 0.67.1: Chor und Schuss-Engel verschwinden sofort
        this.bar.progress(0f);
        this.bar.name(Component.text(bossName() + " vergeht …", color()));
        o.startDeath(gold, players);
        return true;
    }

    // =====================================================================
    // TP8 (0.68): Satans Tod, Keule als Beutetruhe
    // =====================================================================

    /** Liegende Keule des laufenden Todes (gesetzt, wenn die Animation fertig ist). */
    private SatanDeath.Club clubRemnant;

    private boolean startSatanDeath(SatanGiant g) {
        if (g.dying() || this.state != State.PHASE) return false;
        List<Player> players = participants();
        // beschworene Teufel vergehen mit ihm
        for (Servant s : this.manager.servants().servants()) {
            if (!s.body().isValid()) continue;
            String grp = s.group();
            if (grp == null || !(grp.equals(this.group) || grp.equals(SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id())))) continue;
            s.body().getWorld().spawnParticle(Particle.FLAME, s.body().getLocation().add(0, 1, 0), 25, 0.3, 0.6, 0.3, 0.04);
            s.body().getWorld().spawnParticle(Particle.LARGE_SMOKE, s.body().getLocation().add(0, 1, 0), 8, 0.3, 0.6, 0.3, 0.02);
        }
        this.manager.servants().removeGroup(this.group);
        this.manager.servants().removeGroup(SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id()));
        if (!g.startDeath(players)) return false;
        this.bar.progress(0f);
        this.bar.name(Component.text(bossName() + " vergeht …", color()));
        return true;
    }

    /** Von SatanGiant am Ende der Animation: Sieg mit der Keule als Beutetruhe. */
    void satanDied(Location spot, SatanDeath.Club club) {
        this.clubRemnant = club;
        win(club != null ? club.base() : spot);
    }

    /** Satans Keule liegt flach auf dem Boden; Rechtsklick oeffnet die Beute. */
    private void placeClub(SatanDeath.Club c, boolean test) {
        this.manager.remnants().spawn(c.at(), c.base(), c.models(), c.matrices(), c.width(), 3.2f, "Beute des Satans",
                test ? null : inv -> {
                    this.manager.fillRewards(this.kind, inv);
                    BonusLoot.fill(BonusLoot.Tier.BIG, inv);
                }, test);
    }

    /** /fr test endkampf (0.68): Gitter zu, keine Wellen, Satan steht sofort in der Arena. */
    public void startFinal() {
        startFinal(1);
    }

    /** Paket A (0.78): Endkampf-Test direkt in Phase {@code p} (1-3). */
    public void startFinal(int p) {
        if (!hell()) return;
        if (this.state != State.IDLE && this.state != State.WON) fail(false);
        restoreDamage();
        beginHell();
        this.manager.servants().removeGroup(this.group);
        this.wave = hellWaves();
        this.preJump = -1;
        de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
        ensureThrone();
        boolean fromThrone = this.throne != null && this.throne.isValid();
        land(p);
        Location at = landingSpot();
        if (fromThrone && at != null && this.boss instanceof SatanGiant) SatanGiant.landingQuake(at, participants(), null);
        de.patrick.forgottenruins.dimension.SpectatorManager.cheerNow();
    }

    /** Vom OphanielBoss am Ende der Animation: Sieg mit dem Ring als Beutetruhe. */
    void ophanielDied(Location gold) {
        this.remnantAt = gold;
        win(gold);
    }

    /** Ophaniels Ring steckt senkrecht im goldenen Viereck; Rechtsklick oeffnet die Beute. */
    private void placeRing(Location gold, boolean test) {
        double d = this.manager.config().ophaniel.ringDiameter();
        Location c = OphanielBoss.ringRestCenter(gold, d);
        Location base = gold.clone().add(0, -OphanielBoss.craterSink(), 0);
        this.manager.remnants().spawn(c, base, OphanielBoss.bigRingModel(false), OphanielBoss.ringRestMatrix(d, 0f),
                (float) (d * 0.9), (float) (d - de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.death.ring-sink", 0.7)),
                "Beute des Ophaniel", test ? null : inv -> {
                    this.manager.fillRewards(this.kind, inv);
                    BonusLoot.fill(BonusLoot.Tier.BIG, inv);
                }, test);
    }

    /** Truhe mit den Belohnungen (die Gegenstaende kommen mit Phase 6.7 ueber {@link BossManager#setRewardFiller}). */
    private void placeRewardChest(Location at) {
        if (this.remnantAt != null) {                                 // TP9: der Ring ist die Truhe
            placeRing(this.remnantAt, false);
            this.remnantAt = null;
            return;
        }
        if (this.clubRemnant != null) {                               // TP8: Satans Keule ist die Truhe
            placeClub(this.clubRemnant, false);
            this.clubRemnant = null;
            return;
        }
        World w = at.getWorld();
        Location spot = standable(w, at.getX(), at.getZ(), at.getBlockY() - 1);
        if (spot == null) spot = bossSpot();
        if (spot == null) return;
        Block b = spot.getBlock();
        b.setType(Material.CHEST, false);
        if (b.getState() instanceof Chest chest) {
            this.manager.fillRewards(this.kind, chest.getBlockInventory());
            BonusLoot.fill(BonusLoot.Tier.BIG, chest.getBlockInventory());         // KL2: bei jedem Sieg
        }
        w.playSound(spot, "minecraft:block.chest.open", SoundCategory.BLOCKS, 1.0f, 0.8f);
        w.spawnParticle(Particle.END_ROD, spot.clone().add(0.5, 1, 0.5), 30, 0.4, 0.6, 0.4, 0.05);
    }

    // =====================================================================
    // AR21 (0.63): Schaeden an der Einrichtung
    // =====================================================================

    private CathedralDamage damage;

    /** Schaeden in der Kathedrale (nur Himmel), null ausserhalb. */
    public CathedralDamage damage() {
        if (this.kind != DimensionKind.HEAVEN) return null;
        World w = world();
        Location c = center();
        if (w == null || c == null) return null;
        if (this.damage == null || this.damage.world() != w || this.damage.floor() != c.getBlockY()) {
            if (this.damage != null) this.damage.restore();
            this.damage = new CathedralDamage(this.manager.plugin(), w, c.getBlockY());
        }
        return this.damage;
    }

    /** /fr boss reparieren und Niederlage: alles zurueck. */
    public int restoreDamage() {
        int n = this.damage == null ? 0 : this.damage.restore();
        if (this.wreck != null) n += this.wreck.restore();          // 0.68: Saeulen, Geroell, Krater in Satans Arena
        return n;
    }

    // =====================================================================
    // 0.68: Saeulen, Geroell und Krater in Satans Arena
    // =====================================================================

    private ArenaWreck wreck;

    /** Zerstoerung in der Arena (nur Hoelle), null ausserhalb. */
    ArenaWreck wreck() {
        if (this.kind != DimensionKind.HELL) return null;
        World w = world();
        Location c = center();
        if (w == null || c == null) return null;
        if (this.wreck == null || this.wreck.world() != w || this.wreck.floor() != c.getBlockY()) {
            if (this.wreck != null) this.wreck.restore();
            this.wreck = new ArenaWreck(w, c.getBlockY());
        }
        return this.wreck;
    }

    /** Alle Engel auf unserer Seite (Welle und Posten), fuer Ophaniels Heilung. */
    List<Servant> allies() {
        List<Servant> out = new ArrayList<>();
        for (Servant s : this.manager.servants().servants()) {
            if (!s.body().isValid() || s.body().isDead()) continue;
            if (s.praying()) continue;
            String g = s.group();
            if (this.group.equals(g) || postGroup().equals(g) || OphanielPrelude.group(this.kind.id()).equals(g)) out.add(s);
        }
        return out;
    }

    // =====================================================================
    // AR3–AR5 (0.60): Posten auf Balkonen und Chor-Empore
    // =====================================================================

    /** Gruppe der Posten-Engel (getrennt von der Welle, damit sie nicht zum Wellenende zaehlen). */
    private String postGroup() {
        return "posten:" + this.kind.id();
    }

    /** Belegte Plaetze je Posten: Platznummer -> Diener. */
    private final java.util.Map<String, java.util.Map<Integer, UUID>> postSeats = new java.util.HashMap<>();
    /** Zuletzt gefuellter Abschnitt (0–4), fuer /fr boss. */
    private int postSection = -1;

    private static double postVal(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.posts." + key, def);
    }

    /** Figur auf dem Posten: Balkon = v0 Uriel, Empore = v4 Gabriel (bosses.ophaniel.posts.*-figure). */
    private static int postFigure(String post) {
        return (int) Math.round(postVal(post + "-figure", "balcony".equals(post) ? 0 : 4));
    }

    /** Sollzahl je Abschnitt (0 = Phase 1, 1 = Welle 1, 2 = Phase 2, 3 = Welle 2, 4 = Phase 3). */
    static int postCount(String post, int section) {
        List<Integer> list = de.patrick.forgottenruins.BalanceFile.root().getIntegerList("bosses.ophaniel.posts." + post);
        int[] def = "balcony".equals(post) ? new int[]{4, 4, 8, 12, 12} : new int[]{0, 4, 8, 12, 16};
        int i = Math.max(0, Math.min(4, section));
        if (list.isEmpty()) return def[i];
        return Math.max(0, list.get(Math.min(list.size() - 1, i)));
    }

    /**
     * AR5: Zu Beginn eines Abschnitts die Posten auf die Sollzahl bringen. Wer noch lebt, bleibt stehen; freie Plaetze
     * werden der Reihe nach besetzt (die Balkonplaetze sind so sortiert, dass erst jeder Balkon einen Engel bekommt).
     * Mit {@code refill: false} kommen nur so viele neu dazu, wie die Sollzahl gegenueber dem letzten Abschnitt steigt.
     */
    void fillPosts(int section) {
        if (this.lab) return;                                         // 0.84 Labor: keine Schuss-Engel und kein Chor
        if (this.kind != DimensionKind.HEAVEN) return;
        int last = this.postSection;
        this.postSection = section;
        fillPost("balcony", section, last);
        fillPost("choir", section, last);
    }

    private void fillPost(String post, int section, int lastSection) {
        de.patrick.forgottenruins.dimension.CathedralManager.State st = this.manager.cathedrals().state(this.kind);
        World w = world();
        if (st == null || w == null) return;
        List<double[]> spots = "balcony".equals(post) ? st.balconySpots : st.choirSpots;
        if (spots == null || spots.isEmpty()) return;
        java.util.Map<Integer, UUID> seats = this.postSeats.computeIfAbsent(post, k -> new java.util.HashMap<>());
        seats.values().removeIf(id -> {                               // Besiegte geben ihren Platz frei
            Servant s = this.manager.servants().get(id);
            return s == null || !s.body().isValid() || s.body().isDead();
        });
        int want = postCount(post, section);
        if (want > spots.size()) {
            this.manager.plugin().getLogger().warning("Ophaniel: " + want + " Engel für " + post + " gewünscht, aber nur "
                    + spots.size() + " Plätze – nehme " + spots.size() + ".");
            want = spots.size();
        }
        int add = want - seats.size();
        if (postVal("refill", 1) <= 0 && lastSection >= 0) {        // ohne Auffuellen: nur der Zuwachs
            add = Math.min(add, Math.max(0, want - Math.min(spots.size(), postCount(post, lastSection))));
        }
        int figure = postFigure(post);
        double follow = postVal("follow-range", 64);
        for (int i = 0; i < spots.size() && add > 0; i++) {
            if (seats.containsKey(i)) continue;
            double[] sp = spots.get(i);
            Location at = new Location(w, sp[0], sp[1], sp[2], (float) sp[3], 0f);
            Servant s = this.manager.servants().spawn(at, side(), figure, null, postGroup(),
                    this.manager.servants().defaultOptions(side(), figure).withFollowRange(follow));
            s.anchor(at, post);
            seats.put(i, s.body().getUniqueId());
            add--;
        }
    }

    /** Alle Posten weg (Sieg, Niederlage, Reset). */
    private void clearPosts() {
        this.manager.servants().removeGroup(postGroup());
        this.postSeats.clear();
        this.postSection = -1;
    }

    /** Fuer /fr boss: "Balkone 4/4, Empore 3/3". */
    public String postSummary() {
        if (this.kind != DimensionKind.HEAVEN || this.postSection < 0) return "";
        return "Balkone " + this.manager.servants().posted(postGroup(), "balcony").size() + "/" + postCount("balcony", this.postSection)
                + ", Empore " + this.manager.servants().posted(postGroup(), "choir").size() + "/"
                + Math.min(postCount("choir", this.postSection), choirPlaces());
    }

    private int choirPlaces() {
        de.patrick.forgottenruins.dimension.CathedralManager.State st = this.manager.cathedrals().state(this.kind);
        return st == null || st.choirSpots == null ? 0 : st.choirSpots.size();
    }

    // =====================================================================
    // Testbefehle
    // =====================================================================

    /** G1: Testkampf (/fr test boss): scheitert er, bleibt das Portal offen; ein Sieg zaehlt nicht. */
    private boolean test;

    public void setTest(boolean test) {
        this.test = test;
    }

    public boolean isTest() {
        return this.test;
    }

    /** /fr boss phase: in diese Phase springen (Leben auf den Anfang der Phase). */
    public void jumpToPhase(int p) {
        if (hell()) {
            // Paket A (0.78): steht Satan in der Arena, wechselt er die Phase (eine weiter: mit Verletzung und
            // Lava-Heilung wie im Kampf, sonst sofort). Sonst: Phase 1 = Wellen, 2/3 = Endkampf in dieser Phase.
            if (this.state == State.PHASE && this.boss instanceof SatanGiant g && !g.dying()) {
                g.testPhase(p);
                return;
            }
            if (p <= 1) skipToWave(1);
            else startFinal(p);
            return;
        }
        if (this.state == State.IDLE || this.state == State.COUNTDOWN || this.state == State.WON || this.state == State.INTRO) begin();
        this.manager.servants().removeGroup(this.group);
        this.phase = Math.max(1, Math.min(3, p));
        double max = maxHealth();
        double health = phaseStart(this.phase);
        if (this.kind == DimensionKind.HEAVEN && this.boss != null && !OphanielForm.matches(this.boss, this.phase)) {
            this.boss.remove();                                       // AR13: andere Gestalt fuer diese Phase
            this.boss = null;
        }
        if (this.boss == null || !this.boss.body().isValid()) spawnBoss(bossSpot(), health);
        this.boss.body().setHealth(Math.max(1, Math.min(max, health)));
        this.savedHealth = this.boss.body().getHealth();
        this.state = State.PHASE;
        this.entrance = 0;
        this.manager.servants().holdPosts(postGroup(), false, false);
        tune();
        fillPosts(2 * (this.phase - 1));
        this.music.play(this.phase, participants());
        updateBar();
    }

    /** 0.65: /fr boss auftritt 2|3 – Auftritt zu Phase 2 bzw. 3 ansehen (Welle wird uebersprungen). */
    public boolean testEntrance(int p) {
        if (hell() || p < 2 || p > 3) return false;
        if (this.state == State.IDLE || this.state == State.COUNTDOWN || this.state == State.WON || this.state == State.INTRO) begin();
        this.manager.servants().removeGroup(this.group);
        if (this.boss != null) this.boss.remove();
        this.boss = null;
        this.phase = p - 1;
        this.savedHealth = phaseStart(p);
        this.state = State.RETURNING;
        this.ticks = 1;
        startEntrance();
        return true;
    }

    /** /fr boss wave: sofort die naechste Welle. */
    public boolean forceWave() {
        if (hell()) {                                                // SH13: laufende Welle sofort beenden
            if (this.state == State.IDLE || this.state == State.COUNTDOWN || this.state == State.WON) {
                begin();
                return true;
            }
            if (this.state != State.WAVE && this.state != State.BREAK) return false;
            this.manager.servants().removeGroup(this.group);
            if (this.state == State.BREAK) this.ticks = 1;
            return true;
        }
        if (this.state != State.PHASE || this.phase >= 3) return false;
        if (this.boss != null) this.boss.body().setHealth(Math.max(1, threshold(this.phase)));
        startWave();
        return true;
    }

    // =====================================================================
    // Bossleiste
    // =====================================================================

    private void updateBar() {
        if (hell() && updateHellBar()) return;
        if (dying()) return;                                          // TP9: Leiste zeigt "vergeht …"
        switch (this.state) {
            case PHASE -> {                                           // 0.63.1: Leiste zeigt das Leben der laufenden Phase
                double from = threshold(this.phase), span = Math.max(1, phaseStart(this.phase) - from);
                this.bar.name(Component.text(title() + " – Phase " + this.phase
                        + PlayerScaling.barSuffix(this.boss.body(), hell() ? "satan" : "ophaniel"), color()));   // 0.99.2
                this.bar.progress((float) Math.max(0, Math.min(1, (this.savedHealth - from) / span)));
            }
            case WAVE -> {
                int left = this.manager.servants().count(this.group);
                this.bar.name(Component.text("Diener: " + left + " / " + this.waveTotal, color()));
                this.bar.progress(this.waveTotal == 0 ? 0f : (float) left / this.waveTotal);
            }
            case RETURNING -> {
                this.bar.name(Component.text(bossName() + " kehrt zurück …", color()));
                this.bar.progress(1f);
            }
            default -> { }
        }
    }

    /** Bossleiste fuer alle in der Naehe der Arena, solange gekaempft wird. */
    private void updateViewers() {
        boolean show = this.state == State.PHASE || this.state == State.WAVE || this.state == State.RETURNING || this.state == State.WON
                || this.state == State.BREAK || this.state == State.JUMP;
        World w = world();
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        Set<UUID> now = new HashSet<>();
        if (show && w != null && c != null) {
            double r2 = this.manager.config().barRange * this.manager.config().barRange;
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(c) <= r2) now.add(p.getUniqueId());
            }
        }
        for (UUID id : this.barViewers) {
            if (now.contains(id)) continue;
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(this.bar);
        }
        for (UUID id : now) {
            if (this.barViewers.contains(id)) continue;
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) p.showBossBar(this.bar);
        }
        this.barViewers.clear();
        this.barViewers.addAll(now);
    }

    private void hideBar() {
        for (UUID id : this.barViewers) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(this.bar);
        }
        this.barViewers.clear();
        this.bar.progress(1f);
        this.bar.name(Component.text(title()));
    }

    void forgetViewer(UUID id) {
        this.barViewers.remove(id);
    }

    // =====================================================================
    // Zugriff
    // =====================================================================

    public DimensionKind kind() {
        return this.kind;
    }

    public State state() {
        return this.state;
    }

    /** Paket A (0.78): Satan hat die Phase gewechselt (nach der Lava-Heilung). */
    void satanPhase(int p) {
        this.phase = Math.max(1, Math.min(3, p));
        updateBar();
    }

    public int phase() {
        return this.phase;
    }

    public ArenaBoss boss() {
        return this.boss;
    }

    public double savedHealth() {
        return this.savedHealth;
    }

    public int waveLeft() {
        return this.state == State.WAVE ? this.manager.servants().count(this.group) : 0;
    }

    public int waveTotal() {
        return this.waveTotal;
    }

    public String stateName() {
        String posts = postSummary();
        return posts.isEmpty() ? stateNameRaw() : stateNameRaw() + " · " + posts;
    }

    private String stateNameRaw() {
        return switch (this.state) {
            case IDLE -> "Ruhe";
            case COUNTDOWN -> "Countdown (" + Math.max(0, this.ticks / 20) + " s)";
            case PHASE -> hell() ? "Satan in der Arena, Phase " + this.phase
                    + (this.boss instanceof SatanGiant g && g.transforming() ? " (heilt sich in der Lava)" : "") : "Phase " + this.phase;
            case WAVE -> hell() ? "Welle " + this.wave + " / " + hellWaves() + " (" + waveLeft() + " / " + this.waveTotal + " Diener)"
                    : "Welle " + Math.min(2, this.phase) + " (" + waveLeft() + " / " + this.waveTotal + " Diener)";
            case RETURNING -> "Rückkehr";
            case WON -> "besiegt";
            case BREAK -> "Pause vor Welle " + (this.wave + 1) + " / " + hellWaves();
            case JUMP -> "Satan springt in die Arena";
            case INTRO -> this.prelude != null ? this.prelude.describe() : "Intro (" + this.ticks / 20 + " s)";
        };
    }

    /** Beim Abschalten: alles weg, Tor auf (das Portal in der Oberwelt bleibt). */
    void shutdown() {
        hideBar();
        restoreDamage();
        if (this.state != State.IDLE && this.state != State.WON) this.manager.cathedrals().setGate(this.kind, false);
        this.state = State.IDLE;
        if (this.boss != null) this.boss.remove();
        this.boss = null;
        removePrelude();
        endShow();
        clearPosts();
        removeThrone();
        this.preJump = -1;
    }

    // =====================================================================
    // SH13-SH15 (0.52): Kampfablauf in der Hoelle
    // =====================================================================

    private double modelScale() {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.satan.model-scale", 1.0);
    }

    /**
     * 0.52.2: Intro, sobald jemand durchs Tor in die Arena kommt: Die Raenge jubeln, verstummen, Satan spricht (rote
     * Schrift), dann Countdown mit erneutem Jubel. Zeiten und Saetze in {@code bosses.satan.intro}.
     */
    private void tickIntro() {
        this.ticks++;
        var bf = de.patrick.forgottenruins.BalanceFile.root();
        int cheer = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.intro.cheer-seconds", 3.5);
        int pause = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.intro.silence-seconds", 1.5);
        List<String> lines = bf.getStringList("bosses.satan.intro.lines");
        if (lines.isEmpty()) lines = List.of("Willkommen  in  meiner  Arena,|ihr  törichten  Narren!", "HA HA HA HA HA!", "|Möget ihr geschlachtet werden!");
        List<Double> secs = bf.getDoubleList("bosses.satan.intro.line-seconds");
        if (this.ticks == cheer) de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(true);
        int t = cheer + pause;
        for (int i = 0; i < lines.size(); i++) {
            int len = (int) Math.round(20 * (i < secs.size() ? secs.get(i) : 3.0));
            if (this.ticks == t) introLine(lines.get(i), len, "bosses.satan.intro", i);
            t += len;
        }
        if (this.ticks >= t) {
            de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
            de.patrick.forgottenruins.dimension.SpectatorManager.cheerNow();
            this.state = State.COUNTDOWN;
            this.ticks = this.manager.config().startDelayTicks;
        }
    }

    /** Ein Satz Satans: gross in roter Schrift fuer alle im und am Kolosseum; Satan spricht bzw. lacht dazu. */
    private void introLine(String text, int len, String path, int index) {
        boolean laugh = text.replaceAll("[^A-Za-z]", "").matches("(?i)(HA)+");
        speakLine(text, len, false, path, "line-styles", index);
        if (this.throne != null) this.throne.speak(laugh);
    }

    /**
     * Ein Satz des Bosses auf dem Bildschirm (Satan dunkelrot, Ophaniel golden) fuer alle im und am Bau.
     * „oben|unten“ = Teil vor | in der grossen Titelzeile, danach fett als Untertitel; ohne | kurze Saetze gross,
     * lange als Untertitel (0.52.3/0.52.4). {@code strong}: beide Zeilen fett (Ophaniels Befehl).
     */
    void speakLine(String text, int len, boolean strong) {
        speakLine(text, len, strong, null, null, 0);
    }

    // 0.82.1: zitternde Zeile (Intro-Editor „shake“)
    private SpeechStyle.Line shakeStyle;
    private String shakeTop, shakeBottom;
    private int shakeLeft, shakeTotal;

    /**
     * 0.82.1: Satz mit Stil aus dem Intro-Editor ({@link SpeechStyle}): {@code path} = Rede in der balance.yml,
     * {@code lineKey}/{@code index} = Zeilenstil ({@code line-styles}, Index) bzw. ({@code command-style}, -1).
     * Ohne eingetragenen Stil wie frueher.
     */
    void speakLine(String text, int len, boolean strong, String path, String lineKey, int index) {
        TextColor col = hell() ? NamedTextColor.DARK_RED : TextColor.color(0xFFD86E);
        SpeechStyle.Line style = path == null ? null : SpeechStyle.of(path, lineKey, index, col);
        this.shakeLeft = 0;
        if (style != null) {
            int cut = text.indexOf('|');
            String top = cut >= 0 ? text.substring(0, cut) : text;
            String bottom = cut >= 0 ? text.substring(cut + 1) : "";
            // wie im Editor: steht nur unten etwas, bleibt oben leer
            showStyled(top, bottom, style, len, style.fadeInMs(), 0, 0);
            if (style.shake()) {
                this.shakeStyle = style;
                this.shakeTop = top;
                this.shakeBottom = bottom;
                this.shakeLeft = len;
                this.shakeTotal = len;
            }
            return;
        }
        var bold = net.kyori.adventure.text.format.TextDecoration.BOLD;
        int maxBig = de.patrick.forgottenruins.BalanceFile.i("bosses.satan.intro.title-max-length", 16);
        Component line = Component.text(text, col, bold);
        boolean big = text.length() <= maxBig;
        Component upper = big ? line : Component.empty(), lower = big ? Component.empty() : line;
        int cut = text.indexOf('|');
        if (cut >= 0) {
            upper = strong ? Component.text(text.substring(0, cut).trim(), col, bold) : Component.text(text.substring(0, cut).trim(), col);
            lower = Component.text(text.substring(cut + 1).trim(), col, bold);
        }
        Title t = Title.title(upper, lower,
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(Math.max(500, len * 50L - 700)), Duration.ofMillis(400)));
        Location c = center();
        for (Player p : c == null ? participants() : c.getWorld().getPlayers()) {
            if (c != null && p.getLocation().distanceSquared(c) > 110 * 110) continue;
            p.showTitle(t);
        }
    }

    private void showStyled(String top, String bottom, SpeechStyle.Line style, int len, int fadeIn, int jitter, int jx) {
        Component upper = SpeechStyle.render(top, style.top(), jitter, jx);
        Component lower = SpeechStyle.render(bottom, style.bottom(), jitter, -jx);
        long stay = Math.max(100, len * 50L - fadeIn - style.fadeOutMs());
        Title t = Title.title(upper, lower,
                Title.Times.times(Duration.ofMillis(fadeIn), Duration.ofMillis(stay), Duration.ofMillis(style.fadeOutMs())));
        Location c = center();
        for (Player p : c == null ? participants() : c.getWorld().getPlayers()) {
            if (c != null && p.getLocation().distanceSquared(c) > 110 * 110) continue;
            p.showTitle(t);
        }
    }

    /** 0.82.1: zitternde Zeile alle 2 Ticks neu senden – Schrift springt 1 px hoch/runter und zur Seite. */
    private void tickShake() {
        if (this.shakeLeft <= 0 || this.shakeStyle == null) return;
        this.shakeLeft--;
        int elapsed = this.shakeTotal - this.shakeLeft;
        // erst nach dem Einblenden zittern, kurz vor dem Ausblenden aufhoeren
        if (elapsed * 50 < this.shakeStyle.fadeInMs() || this.shakeLeft * 50 < this.shakeStyle.fadeOutMs() + 100) return;
        if (this.shakeLeft % 2 != 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        showStyled(this.shakeTop, this.shakeBottom, this.shakeStyle, this.shakeLeft, 0, r.nextInt(3) - 1, r.nextInt(3) - 1);
    }

    // =====================================================================
    // AR17–AR19 (0.64): Auftakt im Himmel
    // =====================================================================

    /** Neu erscheinender Boss steht schon da (kein Lichtblitz). */
    private boolean quietSpawn;

    /** Gebet beginnt: Ophaniel kniet am Altar, Engel in den Baenken. false ohne Modell (dann Countdown wie frueher). */
    public boolean startPrelude() {
        if (hell()) return false;
        removePrelude();
        this.prelude = OphanielPrelude.start(this, goldSpot());   // 0.65: auf dem goldenen Viereck
        if (this.prelude == null) return false;
        this.state = State.INTRO;
        this.preludeEmpty = 0;
        this.ticks = 0;
        return true;
    }

    private void tickPrelude(List<Player> players) {
        if (this.prelude == null) {
            this.state = State.IDLE;
            return;
        }
        if (!players.isEmpty()) {
            this.music.play(1, players);                              // 0.65: Musik Phase 1 ab dem Betreten
            if (this.age % 10 == 0) this.music.tick(players);
            keepInAisle(players);                                     // 0.65: bis zum Kampf nur der Mittelgang
        } else if (!this.prelude.committed()) {
            this.music.stop();
        }
        if (!this.prelude.committed()) {
            // Gebet: niemand mehr in der Naehe der Kathedrale -> abbauen, zurueck auf Ruhe
            if (this.age % 20 == 0 && nearby().isEmpty()) {
                removePrelude();
                this.state = State.IDLE;
                this.test = false;
            } else {
                this.prelude.tick(players);
            }
            return;
        }
        if (players.isEmpty()) {
            // nach dem Umdrehen (Tore zu) alle tot oder weg: Abbruch ohne Strafe, Tore wieder auf
            if (++this.preludeEmpty >= this.manager.config().failGraceTicks) {
                boolean closed = this.prelude.committed();
                removePrelude();
                this.music.stop();
                if (closed) this.manager.cathedrals().setGate(this.kind, false);
                this.state = State.IDLE;
                this.test = false;
            }
            return;
        }
        this.preludeEmpty = 0;
        if (this.prelude.tick(players)) begin();
    }

    /** Spieler (Ueberleben/Abenteuer) im Umkreis {@code bosses.ophaniel.intro.spawn-range} um die Arena-Mitte. */
    /** 0.81: Spieler im Umkreis (fuer die Zahl der betenden Engel). */
    int nearbyCount() {
        return nearby().size();
    }

    private List<Player> nearby() {
        List<Player> out = new ArrayList<>();
        World w = world();
        Location c = center();
        if (w == null || c == null) return out;
        double r = de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.intro.spawn-range", 96);
        for (Player p : w.getPlayers()) {
            if (p.isDead() || (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE)) continue;
            if (p.getLocation().distanceSquared(c) <= r * r) out.add(p);
        }
        return out;
    }

    // =====================================================================
    // 0.65: goldenes Viereck, Mittelgang, Engel stuermen, Musik, Auftritte zu Phase 2 und 3
    // =====================================================================

    private final BossMusic music = new BossMusic();
    /** Laufender Auftritt (Ticks seit Beginn + 1), 0 = keiner. */
    private int entrance;
    /** Naechster OphanielBoss baut sich so viele Ticks lang auf (Phase 3). */
    private int assembleNext;

    /** Mitte des goldenen Vierecks in der Vierung (Bauplan x 0, z −14), auf dem Boden. */
    Location goldSpot() {
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null) return null;
        int cz = de.patrick.forgottenruins.dimension.CathedralBuilder.crossingZ();
        Location l = standable(c.getWorld(), 0.5, cz + 0.5, c.getBlockY());
        if (l == null) l = new Location(c.getWorld(), 0.5, c.getY(), cz + 0.5);
        l.setYaw(0f);
        return l;
    }

    /**
     * 0.65 (Wunsch 8): Vor dem Kampf darf man nur den Mittelgang entlang bis kurz vor Ophaniel. Wer seitlich in die
     * Baenke, die Seitenschiffe oder ins Querhaus will, wird in den Gang zurueckgesetzt.
     */
    private void keepInAisle(List<Player> players) {
        if (this.prelude == null || !de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.intro.aisle-only", true)) return;
        double half = de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.intro.aisle-half-width", 2.2);
        double gap = de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.intro.aisle-stop", 4);
        double minZ = this.prelude.spot().getZ() + gap;
        double floor = center().getY();
        for (Player p : players) {
            Location l = p.getLocation();
            double x = Math.max(0.5 - half, Math.min(0.5 + half, l.getX()));
            double z = Math.max(minZ, l.getZ());
            boolean high = l.getY() > floor + 2.5;                    // Treppen, Balkone, Empore
            if (Math.abs(x - l.getX()) < 1.0E-6 && Math.abs(z - l.getZ()) < 1.0E-6 && !high) continue;
            Location back = new Location(l.getWorld(), x, floor, z, l.getYaw(), l.getPitch());
            p.teleport(back);
            p.setVelocity(new org.bukkit.util.Vector());
            if (this.age % 20 == 0) {
                p.sendActionBar(Component.text("Ophaniel betet. Bleib im Mittelgang.", color()));
                l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(0, 1, 0), 6, 0.2, 0.5, 0.2, 0.01);
            }
        }
    }

    /** 0.65 (Wunsch 3): Wird Ophaniel getroffen, stuermen alle Engel 30 % schneller auf den Spieler zu. */
    void rallyAngels(Player p) {
        if (p == null || hell() || p.isDead() || (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE)) return;
        int ticks = de.patrick.forgottenruins.BalanceFile.ticks("bosses.ophaniel.rally.seconds", 6);
        double bonus = de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.rally.speed-bonus", 0.3);
        if (ticks <= 0 || bonus <= 0) return;
        for (Servant s : allies()) s.rally(p, ticks, bonus);
    }

    private void darken(List<Player> players, int ticks) {
        for (Player p : players) {
            p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS, ticks, 0, false, false, false));
        }
    }

    private void lighten(List<Player> players) {
        for (Player p : players) {
            var e = p.getPotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            if (e == null || e.getDuration() <= 40) continue;
            p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS, 40, 0, false, false, false));
        }
    }

    private static double ent(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.entrances." + key, def);
    }

    /**
     * Welle besiegt: Engel halten inne (Phase 2: Schuesse und Chor, Phase 3: auch der Chor verstummt), dann wird es
     * dunkel. Phase 2: Chor setzt ein, der Loewe stuerzt aufs goldene Viereck. Phase 3: Kugel und Ringe (15 s).
     */
    private void startEntrance() {
        this.entrance = 1;
        this.manager.servants().holdPosts(postGroup(), true, true);
        for (Player p : participants()) {
            p.playSound(p.getLocation(), "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 1.5f, 0.5f);
        }
    }

    private void tickEntrance(List<Player> players) {
        int t = this.entrance++;
        int quiet = (int) Math.round(ent("silence-seconds", 2) * 20);
        int next = this.phase + 1;
        if (t == quiet) {
            this.phase = next;
            fillPosts(2 * (this.phase - 1));                          // AR5: Phase 2 = Abschnitt 3, Phase 3 = Abschnitt 5
            this.manager.servants().holdPosts(postGroup(), true, true);
            Location gold = goldSpot();
            if (this.phase == 2) {
                darken(players, 20 * 30);
                this.manager.servants().choirStartNow(postGroup());  // Chor setzt ein (Schuss-Engel warten weiter)
                for (Player p : players) p.playSound(p.getLocation(), "minecraft:ambient.cave", SoundCategory.HOSTILE, 1.5f, 0.6f);
                // Loewe hoch ueber dem goldenen Viereck, er stuerzt durch den Radleuchter herab
                Location high = gold.clone();
                double want = center().getY() + ent("lion-height", 30);
                // unter dem Gewoelbe bleiben (Kronleuchter zaehlen nicht, durch die stuerzt er)
                CathedralDamage dmg = damage();
                for (int y = gold.getBlockY() + 3; y <= (int) want + 3; y++) {
                    Block b = gold.getWorld().getBlockAt(gold.getBlockX(), y, gold.getBlockZ());
                    if (!b.isPassable() && !(dmg != null && dmg.chandelier(b) >= 0)) {
                        want = Math.min(want, y - 4.5);
                        break;
                    }
                }
                high.setY(want);
                high.setYaw(0f);
                this.quietSpawn = true;
                spawnBoss(high, this.savedHealth);
                this.quietSpawn = false;
                if (this.boss instanceof OphanielForm f) f.entranceDive(gold);
            } else {
                int build = (int) Math.round(ent("phase3-seconds", 15) * 20);
                darken(players, build + 60);
                this.music.play(3, players);                         // Musik Phase 3, sobald es dunkel ist
                this.assembleNext = build;
                spawnBoss(gold, this.savedHealth);
            }
            return;
        }
        if (t < quiet) return;
        if (this.boss == null || !this.boss.body().isValid()) {       // verschwunden: ohne Auftritt weiter
            finishEntrance(players);
            return;
        }
        this.boss.tick(players);
        boolean done = this.boss instanceof OphanielForm f ? f.entranceLanded()
                : !(this.boss instanceof OphanielBoss o && o.assembling());
        if (done || t > quiet + 20 * 40) finishEntrance(players);
    }

    /** Auftritt vorbei: Phase laeuft, Engel schiessen und singen wieder, Licht kommt zurueck. */
    private void finishEntrance(List<Player> players) {
        this.entrance = 0;
        this.state = State.PHASE;
        this.manager.servants().holdPosts(postGroup(), false, false);
        if (this.boss != null && this.boss.body().isValid()) this.boss.body().setInvulnerable(false);
        if (this.boss == null || !this.boss.body().isValid()) {
            if (this.boss != null) this.boss.remove();
            spawnBoss(goldSpot(), this.savedHealth);
        }
        if (this.phase == 2) this.music.play(2, players);           // Musik Phase 2 ab der Landung
        lighten(players);
        for (Player p : players) {
            p.showTitle(Title.title(Component.empty(), Component.text("Phase " + this.phase, color()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1400), Duration.ofMillis(500))));
        }
        updateBar();
    }

    /** Musik aus, Engel frei, kein Auftritt mehr (Sieg, Niederlage, Abschalten). */
    private void endShow() {
        this.music.stop();
        this.entrance = 0;
        this.assembleNext = 0;
        this.manager.servants().holdPosts(postGroup(), false, false);
    }

    private void removePrelude() {
        if (this.prelude != null) this.prelude.remove();
        this.prelude = null;
        this.manager.servants().removeGroup(OphanielPrelude.group(this.kind.id()));
    }

    /** AR19: Lichtblitz an jedem Posten-Engel (Balkone, Empore), wenn sie zu Kampfbeginn erscheinen. */
    private void postFlash() {
        World w = world();
        if (w == null || this.kind != DimensionKind.HEAVEN) return;
        for (Servant s : this.manager.servants().servants()) {
            if (!postGroup().equals(s.group()) || !s.body().isValid()) continue;
            Location l = s.body().getLocation().add(0, 1.2, 0);
            w.spawnParticle(Particle.END_ROD, l, 16, 0.3, 0.7, 0.3, 0.04);
            w.spawnParticle(Particle.FLASH, l, 1, 0, 0, 0, 0, org.bukkit.Color.fromRGB(255, 240, 200));
        }
    }

    /** Satan auf dem Thron aufstellen, falls er noch nicht sitzt. */
    private void ensureThrone() {
        if (this.throne != null && this.throne.isValid()) return;
        removeThrone();
        Location seat = this.manager.cathedrals().throneFeet();
        Location c = center();
        if (seat == null || c == null) return;
        MichaelFigure fig = SatanFigure.create(this.manager.servants().models(), modelScale());
        if (fig == null) {
            this.manager.plugin().getLogger().warning("Satan: Modell (SH11) fehlt in statues.json – kein Satan auf dem Thron.");
            return;
        }
        this.throne = new SatanThrone(this, fig, this.manager.servants().itemFlip(), seat, c.getY(), this.manager.keyBoss);
    }

    private void removeThrone() {
        if (this.throne != null) this.throne.remove();
        this.throne = null;
    }

    /** Kampf beginnt: Gitter zu, Satan sitzt auf dem Thron, Welle 1. */
    private void beginHell() {
        if (this.wreck != null && !this.manager.isDefeated(this.kind)) this.wreck.restore();   // 0.68: Reste eines Testkampfs weg
        this.manager.cathedrals().setGate(this.kind, true);
        this.phase = 1;
        this.emptyTicks = 0;
        this.savedHealth = this.manager.config().side(this.kind).health();
        ensureThrone();
        Title t = Title.title(Component.text(bossName(), color()), Component.text(bossTitle(), NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(2500), Duration.ofMillis(800)));
        for (Player p : participants()) {
            p.showTitle(t);
            p.playSound(p.getLocation(), "minecraft:entity.wither.spawn", SoundCategory.HOSTILE, 0.8f, 0.5f);
        }
        this.wave = 0;
        this.state = State.BREAK;
        this.ticks = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.waves.first-delay-seconds", 3);
        updateViewers();
        updateBar();
    }

    private void tickHell(List<Player> players) {
        if (this.state == State.PHASE) {
            tickPhase();
            reinforce(players);
            return;
        }
        if (this.throne != null && !this.throne.isValid()) {               // Chunk entladen o. ae.: neu aufstellen
            boolean wasJumping = this.throne.jumping();
            removeThrone();
            ensureThrone();
            if (wasJumping) {
                land();
                return;
            }
        }
        boolean landed = this.throne != null && this.throne.tick(players, this.state == State.WAVE || this.state == State.BREAK);
        switch (this.state) {
            case BREAK -> {
                if (--this.ticks <= 0) startHellWave(this.wave + 1);
                updateBar();
            }
            case WAVE -> {
                updateBar();
                if (this.manager.servants().count(this.group) > 0) return;
                if (this.wave < hellWaves()) {
                    this.state = State.BREAK;
                    this.ticks = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.waves.pause-seconds", 4);
                    for (Player p : players) {
                        p.sendActionBar(Component.text("Welle " + this.wave + " ist besiegt. Die nächste kommt …", color()));
                    }
                } else {
                    startJump(players);
                }
            }
            case JUMP -> {
                if (this.throne != null && tickPreJump(players)) return;
                if (this.throne == null || landed) land();
                updateBar();
            }
            default -> { }
        }
    }

    // =====================================================================
    // 0.81: /fr test spawnpunkte – wo erscheinen die Diener?
    // =====================================================================

    private record Mark(Location at, String label, int rgb) {}

    /**
     * Zeigt fuer {@code seconds} Sekunden alle Stellen, an denen in dieser Arena Diener erscheinen: jede Welle in eigener
     * Farbe (Beschriftung W1, W2, …), im Himmel dazu die betenden Engel (G) und Balkon-/Chorplaetze (B/C), in der Hoelle
     * Beispielstellen fuer den Nachschub in Satans Phasen (N). Gerechnet fuer {@code players} Spieler.
     * @return Zusammenfassung fuer den Chat, oder null, wenn die Arena nicht gebaut ist
     */
    public String showSpawnPoints(int players, int seconds) {
        Location c = center();
        if (c == null || world() == null) return null;
        int pl = Math.max(1, players);
        List<Mark> marks = new ArrayList<>();
        StringBuilder sum = new StringBuilder();
        if (hell()) {
            int[] colors = {0xFF3030, 0xFF9020, 0xFFE040, 0xFF40FF, 0x40FFFF, 0xFFFFFF};
            List<Integer> sizes = de.patrick.forgottenruins.BalanceFile.root().getIntegerList("bosses.satan.waves.sizes");
            double factor = de.patrick.forgottenruins.BalanceFile.d("bosses.satan.waves.per-extra-player-factor", 0.25);
            for (int w = 1; w <= hellWaves(); w++) {
                int base = sizes.isEmpty() ? 4 + 4 * w : sizes.get(Math.min(sizes.size() - 1, w - 1));
                int count = Math.max(1, PlayerScaling.scaled(base, factor, pl));
                List<Integer> figs = this.manager.servants().mixFigures(MIX_HELL, "bosses.satan.waves.figures", side(), count, w, null);
                int fl = 0;
                for (int v : figs) if (flyer(v)) fl++;
                List<Location> spots = hellSpots(count - fl);
                for (Location l : spots) marks.add(new Mark(l, "W" + w, colors[(w - 1) % colors.length]));
                sum.append("W").append(w).append(": ").append(spots.size()).append("/").append(count - fl)
                        .append(" + ").append(fl).append(" Flug  ");
            }
            for (Location l : pillarTops()) marks.add(new Mark(l, "F", 0xA040FF));
            int n = 0;
            for (int i = 0; i < 16; i++) {
                Location l = wanderSpot();
                if (l == null) continue;
                marks.add(new Mark(l, "N", 0xB04000));
                n++;
            }
            sum.append("| N = ").append(n).append(" Beispielstellen für den Nachschub (zufällig, mind. ")
                    .append((int) de.patrick.forgottenruins.BalanceFile.d("bosses.satan.reinforcements.min-distance", 10))
                    .append(" Blöcke von den Spielern)");
        } else {
            BossConfig cfg = this.manager.config();
            int[] colors = {0xFFD040, 0xFFFFFF};
            boolean ring = de.patrick.forgottenruins.BalanceFile.b("bosses.wave-ring.enabled", true);
            for (int w = 1; w <= 2; w++) {
                int count = heavenWaveSize(w, pl);
                List<Location> spots = ring ? ringSpots(count) : lineSpots(count);
                for (Location l : spots) marks.add(new Mark(l, "W" + w, colors[w - 1]));
                sum.append("W").append(w).append(": ").append(spots.size()).append("/").append(count).append("  ");
            }
            int g = OphanielPrelude.angelsFor(pl);
            List<Location> pray = OphanielPrelude.benchSpots(this, g);
            for (Location l : pray) marks.add(new Mark(l, "G", 0x40E0FF));
            sum.append("| G (Gebet): ").append(pray.size()).append("/").append(g);
            var st = this.manager.cathedrals().state(this.kind);
            if (st != null) {
                World w = world();
                for (double[] b : st.balconySpots) marks.add(new Mark(new Location(w, b[0], b[1], b[2]), "B", 0xFFF0A0));
                for (double[] b : st.choirSpots) marks.add(new Mark(new Location(w, b[0], b[1], b[2]), "C", 0x6090FF));
                sum.append("  B: ").append(st.balconySpots.size()).append("  C: ").append(st.choirSpots.size());
            }
        }
        // Beschriftungen und Partikelsaeulen
        List<org.bukkit.entity.TextDisplay> labels = new ArrayList<>();
        for (Mark m : marks) {
            Location at = m.at().clone().add(0, 2.3, 0);
            labels.add(at.getWorld().spawn(at, org.bukkit.entity.TextDisplay.class, td -> {
                td.text(Component.text(m.label(), TextColor.color(m.rgb())));
                td.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                td.setSeeThrough(true);
                td.setShadowed(true);
                td.setPersistent(false);
                td.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
            }));
        }
        int[] left = {Math.max(1, seconds)};
        org.bukkit.Bukkit.getScheduler().runTaskTimer(this.manager.plugin(), task -> {
            if (--left[0] < 0) {
                task.cancel();
                for (var td : labels) if (td.isValid()) td.remove();
                return;
            }
            for (Mark m : marks) {
                org.bukkit.Color col = org.bukkit.Color.fromRGB(m.rgb());
                for (double dy = 0.1; dy <= 2.0; dy += 0.3) {
                    m.at().getWorld().spawnParticle(Particle.DUST, m.at().clone().add(0, dy, 0), 1, 0, 0, 0, 0,
                            new Particle.DustOptions(col, 1.3f));
                }
            }
        }, 0L, 20L);
        return sum.toString();
    }

    /**
     * 0.83 (Tabelle 09.12.): Groesse einer Himmelswelle: {@code bosses.wave-N.base} x (1 + {@code per-extra-player-factor}
     * x (Spieler - 1)), gerundet. Ohne Faktor wie frueher mit {@code per-extra-player} (feste Zahl je Spieler).
     */
    int heavenWaveSize(int wave, int players) {
        BossConfig cfg = this.manager.config();
        String key = "bosses.wave-" + wave + ".per-extra-player-factor";
        if (de.patrick.forgottenruins.BalanceFile.root().isSet(key)) {
            return PlayerScaling.scaled(cfg.waveBase[wave - 1], de.patrick.forgottenruins.BalanceFile.d(key, 0.25), players);
        }
        return cfg.waveBase[wave - 1] + cfg.wavePerPlayer[wave - 1] * Math.max(0, players - 1);
    }

    /** Ticks bis zur naechsten Verstaerkung in Satans Phasen. */
    private int reinforceIn;

    /**
     * Paket B (0.80): In Satans Phasen steigen immer wieder Teufel aus dem Sand, damit die Arena nicht leer wirkt. Sind
     * weniger als {@code bosses.satan.reinforcements.min-alive} [Phase 1, 2, 3] Teufel unterwegs (plus
     * {@code per-extra-player} je weiterem Spieler), kommen alle {@code interval-seconds} bis zu {@code per-burst} neue –
     * weit weg von den Spielern, mit Lavafontaene und Grollen. Sie zaehlen zur selben Gruppe wie die beschworenen
     * (bosses.satan.attacks.beschwoerung.max-alive gilt fuer beide zusammen nicht mehr, s. dort).
     */
    private void reinforce(List<Player> players) {
        if (this.lab) return;                                         // 0.84 Labor: kein Nachschub
        String pre = "bosses.satan.reinforcements.";
        if (!de.patrick.forgottenruins.BalanceFile.b(pre + "enabled", true) || players.isEmpty()) return;
        if (!(this.boss instanceof SatanGiant g) || g.dying() || g.transitioning()) return;
        if (--this.reinforceIn > 0) return;
        this.reinforceIn = Math.max(20, de.patrick.forgottenruins.BalanceFile.ticks(pre + "interval-seconds", 8));
        List<Integer> mins = de.patrick.forgottenruins.BalanceFile.root().getIntegerList(pre + "min-alive");
        int ph = Math.max(1, Math.min(3, g.giantPhase()));
        int min = mins.isEmpty() ? 2 + ph : mins.get(Math.min(mins.size() - 1, ph - 1));
        min += (int) Math.ceil(min * de.patrick.forgottenruins.BalanceFile.d(pre + "per-extra-player-factor", 0.2)
                * Math.max(0, players.size() - 1) - 1e-9);
        String grp = SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id());
        int alive = this.manager.servants().count(grp);
        int n = Math.min(Math.max(0, min - alive), Math.max(1, de.patrick.forgottenruins.BalanceFile.i(pre + "per-burst", 2)));
        double minDist = de.patrick.forgottenruins.BalanceFile.d(pre + "min-distance", 10);
        List<Integer> figs = this.manager.servants().mixFigures(MIX_HELL, "bosses.satan.waves.figures", side(), n, 0,
                this.manager.servants().aliveByVariant(grp));   // 0.82: alive-max je Figur
        List<Location> tops = pillarTops();
        for (int i = 0; i < n; i++) {
            int v = figs.get(i);
            Location at = flyer(v) && !tops.isEmpty() ? tops.get(ThreadLocalRandom.current().nextInt(tops.size()))
                    : farSpot(players, minDist);
            if (at == null) continue;
            Player tgt = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            this.manager.servants().spawn(at, side(), v, tgt, grp);
            World w = at.getWorld();
            w.spawnParticle(Particle.LAVA, at.clone().add(0, 0.5, 0), 25, 0.6, 0.6, 0.6, 0);
            w.spawnParticle(Particle.FLAME, at.clone().add(0, 0.3, 0), 40, 0.5, 1.2, 0.5, 0.05);
            w.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), 40, 0.7, 0.2, 0.7, 0, Material.NETHERRACK.createBlockData());
            w.playSound(at, "minecraft:entity.zombie_villager.converted", SoundCategory.HOSTILE, 2.0f, 0.5f);
            w.playSound(at, "minecraft:block.lava.extinguish", SoundCategory.HOSTILE, 1.5f, 0.6f);
        }
    }

    // =====================================================================
    // 0.84 Schadens-Labor
    // =====================================================================

    private boolean lab;

    /** Laeuft hier das Schadens-Labor (Boss greift nur auf Befehl an, keine Wellen, kein Nachschub, keine Schuss-Engel)? */
    public boolean lab() {
        return this.lab;
    }

    /** Labor starten: Testkampf direkt in Phase {@code phase}, ohne Diener. Der Boss ist danach {@link #boss()}. */
    public void startLab(int phase) {
        if (this.state != State.IDLE && this.state != State.WON) fail(false);
        setTest(true);
        this.lab = true;
        if (hell()) startFinal(Math.max(1, Math.min(3, phase)));
        else jumpToPhase(Math.max(1, Math.min(3, phase)));
        this.lab = true;
        clearPosts();
        this.manager.servants().removeGroup(this.group);
        this.manager.servants().removeGroup(SatanThrone.EXTRA_GROUP.replace("hell", this.kind.id()));
    }

    /** Labor beenden: Kampf wie bei einem abgebrochenen Test zuruecksetzen. */
    public void endLab() {
        if (!this.lab) return;
        fail(false);
    }

    /** Aktuelle Phase (fuer das Labor). */
    public int phaseNow() {
        return this.phase;
    }

    /** 0.82: Mischung der Teufel in Satans Arena (Gewicht, Hoechstzahl je Welle, gleichzeitig lebend). */
    static final String MIX_HELL = "bosses.satan.mix";
    /** 0.82: Mischung der Engel in Ophaniels Wellen und beim Gebet. */
    static final String MIX_HEAVEN = "bosses.wave-mix";

    /** Fliegt diese Figur dauerhaft (Teufel v3 Focalor, v5 Malphas)? */
    boolean flyer(int v) {
        return side() == StatueKind.TEUFEL && (v == 3 || v == 5);
    }

    /** 0.82: Plaetze fuer Boden-Teufel – in der Hoelle auf der Ellipse, sonst wie bisher. */
    List<Location> hellSpots(int n) {
        return this.kind == DimensionKind.HELL && de.patrick.forgottenruins.BalanceFile.b("bosses.satan.wave-ellipse.enabled", true)
                ? ellipseSpots(n) : lineSpots(n);
    }

    /**
     * 0.82.1: Plaetze fuer eine Satan-Welle, verteilt ueber die ganze Arena auf mehreren Ellipsen um das Lavaloch
     * ({@code bosses.satan.wave-ellipse.rings}: Liste von [rx, rz]). Die Teufel werden nach Umfang auf die Ringe
     * aufgeteilt, auf jedem Ring gleichmaessig nach Bogenlaenge, Startpunkt je Ring zufaellig, Blick zur Mitte.
     * Saeulen und Lavaloch werden umgangen (Stelle ein Stueck nach innen/aussen verschoben).
     * (0.82 hatte einen Fehler: nach dem Umlauf rutschten alle Punkte an dieselbe Stelle – daher „nur auf einer Seite“.)
     */
    List<Location> ellipseSpots(int n) {
        List<Location> out = new ArrayList<>();
        Location c = floorCenter();   // 0.82.2: Mitte = Lavaloch, nicht der Platz vor dem Thron
        if (c == null || n <= 0) return out;
        World w = c.getWorld();
        int floor = c.getBlockY();
        List<double[]> rings = new ArrayList<>();
        for (Object o : de.patrick.forgottenruins.BalanceFile.root().getList("bosses.satan.wave-ellipse.rings", List.of())) {
            if (o instanceof List<?> l && l.size() >= 2 && l.get(0) instanceof Number a && l.get(1) instanceof Number b) {
                rings.add(new double[] {a.doubleValue(), b.doubleValue()});
            }
        }
        if (rings.isEmpty()) rings = List.of(new double[] {27, 16}, new double[] {18, 11});
        // Umfang je Ring (Bogenlaenge abgetastet)
        int samples = 720;
        List<double[]> lens = new ArrayList<>();
        double sum = 0;
        for (double[] r : rings) {
            double[] len = new double[samples + 1];
            double px = r[0], pz = 0;
            for (int i = 1; i <= samples; i++) {
                double a = 2 * Math.PI * i / samples;
                double x = r[0] * Math.cos(a), z = r[1] * Math.sin(a);
                len[i] = len[i - 1] + Math.hypot(x - px, z - pz);
                px = x; pz = z;
            }
            lens.add(len);
            sum += len[samples];
        }
        // Anzahl je Ring nach Umfang (Rest an die aeusseren)
        int[] count = new int[rings.size()];
        int given = 0;
        for (int r = 0; r < rings.size(); r++) {
            count[r] = (int) Math.floor(n * lens.get(r)[samples] / sum);
            given += count[r];
        }
        for (int r = 0; given < n; r = (r + 1) % rings.size()) { count[r]++; given++; }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int r = 0; r < rings.size(); r++) {
            double ax = rings.get(r)[0], az = rings.get(r)[1];
            double[] len = lens.get(r);
            double total = len[samples];
            double offset = rnd.nextDouble();
            for (int i = 0; i < count[r]; i++) {
                double target = ((offset + (double) i / count[r]) % 1.0) * total;
                // Binaersuche statt fortlaufendem Zeiger (der war der Fehler in 0.82)
                int lo = 0, hi = samples;
                while (lo < hi) {
                    int mid = (lo + hi) >>> 1;
                    if (len[mid] < target) lo = mid + 1; else hi = mid;
                }
                double a = 2 * Math.PI * lo / samples;
                Location l = null;
                for (double f : new double[] {1.0, 0.92, 1.08, 0.84, 1.16, 0.76}) {
                    l = standable(w, c.getX() + ax * f * Math.cos(a), c.getZ() + az * f * Math.sin(a), floor);
                    if (l != null) break;
                }
                if (l == null) continue;
                l.setYaw((float) Math.toDegrees(Math.atan2(-(c.getX() - l.getX()), c.getZ() - l.getZ())));
                out.add(l);
            }
        }
        // abwechselnd innen/aussen ausgeben, damit kleine Wellen nicht nur auf einem Ring stehen
        java.util.Collections.shuffle(out);
        return out;
    }

    /**
     * 0.82 (Wunsch 08.12.): Plaetze oben auf den Basaltsaeulen der Arena (fuer Flug-Teufel). Nur Saeulen, die noch
     * mindestens 4 Bloecke hoch stehen.
     */
    List<Location> pillarTops() {
        List<Location> out = new ArrayList<>();
        if (this.kind != DimensionKind.HELL) return out;
        Location c = this.manager.cathedrals().arenaCenter(this.kind);
        if (c == null) return out;
        World w = c.getWorld();
        int floor = c.getBlockY();
        for (de.patrick.forgottenruins.dimension.ColosseumBuilder.Pillar p
                : de.patrick.forgottenruins.dimension.ColosseumBuilder.arenaPillarPlan(w.getSeed())) {
            for (int y = floor + p.height() + 2; y >= floor + 4; y--) {
                Block b = w.getBlockAt(p.x(), y, p.z());
                if (b.getType().isSolid() && b.getRelative(0, 1, 0).isPassable() && b.getRelative(0, 2, 0).isPassable()) {
                    Location l = b.getLocation().add(0.5, 1.0, 0.5);
                    l.setYaw((float) Math.toDegrees(Math.atan2(-(c.getX() - l.getX()), c.getZ() - l.getZ())));
                    out.add(l);
                    break;
                }
            }
        }
        java.util.Collections.shuffle(out);
        return out;
    }

    /** Freie Stelle in der Arena, moeglichst weit weg von allen Spielern (mindestens {@code minDist}). */
    private Location farSpot(List<Player> players, double minDist) {
        Location best = null;
        double bestD = minDist * minDist;
        for (int i = 0; i < 10; i++) {
            Location l = wanderSpot();
            if (l == null) continue;
            double d = Double.MAX_VALUE;
            for (Player p : players) if (p.getWorld() == l.getWorld()) d = Math.min(d, p.getLocation().distanceSquared(l));
            if (d >= bestD) { bestD = d; best = l; }
        }
        return best;
    }

    /** Welle {@code n}: zufaellig gemischte Diener-Teufel in zwei Reihen links und rechts des Lavalochs. */
    private void startHellWave(int n) {
        this.wave = Math.max(1, Math.min(hellWaves(), n));
        List<Player> players = participants();
        List<Integer> sizes = de.patrick.forgottenruins.BalanceFile.root().getIntegerList("bosses.satan.waves.sizes");
        int base = sizes.isEmpty() ? 4 + 4 * this.wave : sizes.get(Math.min(sizes.size() - 1, this.wave - 1));
        // 0.83 (Tabelle 09.12.): je weiterem Spieler +25 %, gerundet, z. B. 2 Spieler: 10/15/20/25
        double factor = de.patrick.forgottenruins.BalanceFile.d("bosses.satan.waves.per-extra-player-factor", 0.25);
        int count = Math.max(1, PlayerScaling.scaled(base, factor, players.size()));   // 0.83: kaufmaennisch gerundet
        // 0.82: ausgeglichene Mischung (bosses.satan.mix), Boden-Teufel auf einer Ellipse rund um die Arena,
        // Flug-Teufel oben auf den Saeulen
        List<Integer> figures = this.manager.servants().mixFigures(MIX_HELL, "bosses.satan.waves.figures", side(), count,
                this.wave, null);
        int flyers = 0;
        for (int v : figures) if (flyer(v)) flyers++;
        List<Location> spots = hellSpots(count - flyers);
        List<Location> tops = pillarTops();
        this.waveTotal = 0;
        int g = 0, t = 0;
        for (int i = 0; i < count; i++) {
            int v = figures.get(i);
            Location at;
            if (flyer(v) && !tops.isEmpty()) at = tops.get(t++ % tops.size());
            else at = g < spots.size() ? spots.get(g++) : randomSpot(players);
            if (at == null) continue;
            Player target = players.isEmpty() ? null : players.get(i % players.size());
            this.manager.servants().spawn(at, side(), v, target, this.group);
            this.waveTotal++;
        }
        this.state = State.WAVE;
        for (Player p : players) {
            p.showTitle(Title.title(Component.empty(), Component.text("Welle " + this.wave + " / " + hellWaves() + ": "
                            + this.waveTotal + " Teufel", color()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), "minecraft:entity.ghast.warn", SoundCategory.HOSTILE, 0.8f, 0.5f);
        }
        updateBar();
    }

    /**
     * Nach Welle 6: 0.53.1 erst eine kurze Rede vom Thron (Raenge still, rote Schrift wie im Intro), dann steht Satan
     * auf und springt in die Arena (SH15); beim Absprung jubeln die Raenge. Saetze in {@code bosses.satan.pre-jump}.
     */
    private void startJump(List<Player> players) {
        this.state = State.JUMP;
        if (this.throne != null && de.patrick.forgottenruins.BalanceFile.b("bosses.satan.pre-jump.enabled", true)
                && !preJumpLines().isEmpty()) {
            this.preJump = 0;
            de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(true);
            updateBar();
            return;
        }
        doJump(players);
    }

    private static List<String> preJumpLines() {
        var bf = de.patrick.forgottenruins.BalanceFile.root();
        if (!bf.isSet("bosses.satan.pre-jump.lines")) {
            return List.of("Ihr konntet |meine Gladiatoren besiegen", "Aber jetzt", "Spiel ICH mit");
        }
        return bf.getStringList("bosses.satan.pre-jump.lines");
    }

    /** Rede vor dem Sprung; true, solange sie laeuft. */
    private boolean tickPreJump(List<Player> players) {
        if (this.preJump < 0) return false;
        int start = de.patrick.forgottenruins.BalanceFile.ticks("bosses.satan.pre-jump.delay-seconds", 1.5);
        List<String> lines = preJumpLines();
        List<Double> secs = de.patrick.forgottenruins.BalanceFile.root().getDoubleList("bosses.satan.pre-jump.line-seconds");
        int t = start;
        for (int i = 0; i < lines.size(); i++) {
            int len = (int) Math.round(20 * (i < secs.size() ? secs.get(i) : 3.0));
            if (this.preJump == t) introLine(lines.get(i), len, "bosses.satan.pre-jump", i);
            t += len;
        }
        if (this.preJump >= t) {
            this.preJump = -1;
            de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
            doJump(players);
            return false;
        }
        this.preJump++;
        return true;
    }

    private void doJump(List<Player> players) {
        for (Player p : players) {
            p.showTitle(Title.title(Component.text("Satan erhebt sich", color()), Component.text("Herrscher der Unterwelt", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2000), Duration.ofMillis(600))));
        }
        if (this.throne != null) this.throne.jump(landingSpot());
        updateBar();
    }

    /** Landestelle: Sand zwischen Thron-Bastion und Lavaloch, Blick nach Sueden. */
    private Location landingSpot() {
        Location c = center();
        double z = de.patrick.forgottenruins.BalanceFile.d("bosses.satan.arena.landing-z", -15.5);
        Location l = c == null ? null : standable(c.getWorld(), 0.5, z, c.getBlockY());
        if (l == null && c != null) l = new Location(c.getWorld(), 0.5, c.getY(), z);
        if (l != null) l.setYaw(0f);
        return l;
    }

    private void land() {
        land(1);
    }

    /**
     * Gelandet: Satan bekommt Trefferbox und Lebensleiste, der Kampf beginnt in Phase {@code startPhase} (Paket A:
     * 1 im echten Kampf; 2/3 nur im Test, dann mit dem Leben zu Beginn dieser Phase und schon fehlendem Horn/Arm).
     */
    private void land(int startPhase) {
        List<Player> players = participants();
        Location at = landingSpot();
        if (at == null) return;
        double max = this.manager.config().side(this.kind).health();
        this.phase = Math.max(1, Math.min(3, startPhase));
        double startHealth = max * SatanGiant.phaseStartShare(this.phase);
        SatanThrone fromThrone = this.throne != null && this.throne.isValid() ? this.throne : null;
        if (fromThrone != null) {
            MichaelFigure fig = this.throne.figure();
            this.throne.detach();
            this.throne = null;
            this.boss = new SatanGiant(this, fig, this.manager.servants().itemFlip(), at, 0f, max, startHealth, this.manager.keyBoss);
        } else {
            removeThrone();
            at.setYaw(0f);
            spawnBoss(at, startHealth);
        }
        this.state = State.PHASE;
        this.savedHealth = this.boss != null ? this.boss.body().getHealth() : max;
        if (this.boss instanceof SatanGiant && fromThrone == null) SatanGiant.landingQuake(at, players, null);   // Rueckfall ohne Sprung
        updateBar();
    }

    /** Zufaellige freie Stelle in der Arena {@code min}..{@code max} Bloecke neben dem Spieler (fuer geworfene Teufel). */
    Location spotNear(Player p, double min, double max) {
        Location c = center();
        if (c == null) return null;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 30; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
            Location l = standable(c.getWorld(), p.getLocation().getX() + Math.cos(a) * d, p.getLocation().getZ() + Math.sin(a) * d,
                    c.getBlockY());
            if (l != null) return l;
        }
        return randomSpot(List.of(p));
    }

    /** /fr boss welle <n>: Wellen ueberspringen (laufende Diener weg, Welle n beginnt). */
    public void skipToWave(int n) {
        if (!hell()) return;
        if (this.state == State.IDLE || this.state == State.COUNTDOWN || this.state == State.WON) beginHell();
        if (this.boss != null) {
            this.boss.remove();
            this.boss = null;
        }
        this.manager.servants().removeGroup(this.group);
        ensureThrone();
        startHellWave(n);
    }

    /** /fr boss sprung: Wellen beenden, Satan springt sofort. */
    public void forceJump() {
        if (!hell()) return;
        if (this.state == State.IDLE || this.state == State.COUNTDOWN || this.state == State.WON) beginHell();
        if (this.state == State.PHASE || this.state == State.JUMP) return;
        this.manager.servants().removeGroup(this.group);
        this.wave = hellWaves();
        ensureThrone();
        startJump(participants());
    }

    /** Bossleiste in der Hoelle. Liefert false, wenn der normale Fall gilt. */
    private boolean updateHellBar() {
        if (dying()) return true;                                     // TP8: Leiste zeigt "vergeht …"
        switch (this.state) {
            case WAVE -> {
                int left = this.manager.servants().count(this.group);
                this.bar.name(Component.text("Welle " + this.wave + " / " + hellWaves() + " – Teufel: " + left + " / " + this.waveTotal, color()));
                this.bar.progress(this.waveTotal == 0 ? 0f : (float) left / this.waveTotal);
                return true;
            }
            case BREAK -> {
                this.bar.name(Component.text(this.wave == 0 ? title() : "Welle " + (this.wave + 1) + " / " + hellWaves() + " kommt …", color()));
                this.bar.progress(1f - (float) this.wave / hellWaves());
                return true;
            }
            case JUMP -> {
                this.bar.name(Component.text(title() + " erhebt sich …", color()));
                this.bar.progress(1f);
                return true;
            }
            case PHASE -> {
                double max = this.manager.config().side(this.kind).health();
                boolean healing = this.boss instanceof SatanGiant g && g.transforming();
                this.bar.name(Component.text(healing ? title() + " – heilt sich in der Lava (unverwundbar)"
                        : title() + " – Phase " + this.phase + PlayerScaling.barSuffix(this.boss.body(), "satan"), color()));   // 0.99.2
                this.bar.progress((float) Math.max(0, Math.min(1, this.savedHealth / max)));
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
