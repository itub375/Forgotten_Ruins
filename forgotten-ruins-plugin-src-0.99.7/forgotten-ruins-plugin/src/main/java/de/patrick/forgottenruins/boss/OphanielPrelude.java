package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.statue.StatueKind;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Paket 2F (AR17–AR19, 0.64): Auftakt des Ophaniel-Kampfs.
 * <pre>
 *  GEBET ──(Spieler auf 5 Bloecke heran)──► UMDREHEN (Tore zu) ──► REDE (Saetze nacheinander)
 *        ──► BEFEHL (Hand erheben, Engel stehen auf, „Beseitigt diesen Schandfleck!“) ──► Kampf (Phase 1)
 * </pre>
 * Ophaniel ist bis zum Kampf nur eine Figur (Menschengestalt, kniend vor dem Altar, Ruecken zum Langhaus); die Engel in
 * den Baenken sind echte Diener, die bis zum Befehl regungslos und unverwundbar beten. Werte unter
 * {@code bosses.ophaniel.intro}.
 */
final class OphanielPrelude {

    /** Gruppe der Bank-Engel (eigene Gruppe: sie zaehlen nicht zu den Wellen, bleiben aber im Kampf). */
    static String group(String kindId) {
        return "auftakt:" + kindId;
    }

    enum Stage { PRAYER, TURN, SPEECH, COMMAND, DONE }

    private final BossFight fight;
    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final Location at;
    private final List<UUID> angels = new ArrayList<>();
    private float yaw;
    private Stage stage = Stage.PRAYER;
    private int ticks;
    private int age;
    private Player speaker;
    /** 0.65: Ticks, seit ein Spieler die Kathedrale betreten hat (nach stand-up-seconds steht Ophaniel auf). */
    private int inside;

    private OphanielPrelude(BossFight fight, MichaelFigure figure, boolean itemFlip, Location at) {
        this.fight = fight;
        this.figure = figure;
        this.itemFlip = itemFlip;
        this.at = at.clone();
        this.yaw = at.getYaw();
    }

    private static double c(String key, double def) {
        return BalanceFile.d("bosses.ophaniel.intro." + key, def);
    }

    static boolean enabled() {
        return BalanceFile.b("bosses.ophaniel.intro.enabled", true);
    }

    /**
     * AR17: Ophaniel kniet betend vor dem Altar (Blick zum Altar), in den vorderen Bankreihen beten Engel.
     * @return null ohne Modell der Menschengestalt (dann beginnt der Kampf wie frueher mit dem Countdown)
     */
    static OphanielPrelude start(BossFight fight, Location spot) {
        if (spot == null) return null;
        BossManager m = fight.manager();
        MichaelFigure fig = OphanielForm.figure(m.servants().models(), OphanielForm.Shape.MENSCH,
                BalanceFile.d(OphanielForm.Shape.MENSCH.cfg("model-scale"), 1.0));
        if (fig == null) return null;
        Location at = spot.clone();
        at.setYaw(180f);                                              // Blick nach Norden, zum Altar
        boolean flip = m.servants().itemFlip();
        fig.spawn(at, 180f, OphanielForm.Shape.MENSCH.pose("beten"), flip);
        OphanielPrelude p = new OphanielPrelude(fight, fig, flip, at);
        p.spawnAngels();
        return p;
    }

    /** Engel in den Baenken: zwischen den Bankreihen, links und rechts des Mittelgangs, von vorn nach hinten. */
    private void spawnAngels() {
        topUpAngels(angelsFor(1), false);
    }

    /**
     * 0.81/0.83: Wie viele betende Engel bei {@code players} Spielern? (0.81 hatte die Liste {@code angels-by-players}):
     * 1. Wert = 1 Spieler, 2. = 2 Spieler, … (bei mehr Spielern gilt der letzte); leer = immer {@code angels}.
     */
    static int angelsFor(int players) {
        // 0.83 (Tabelle 09.12.): angels x (1 + angels-per-extra-player-factor x (Spieler - 1)), gerundet; 6 -> 8 -> 10 …
        int base = (int) Math.round(c("angels", 6));
        return PlayerScaling.scaled(base, c("angels-per-extra-player-factor", 1.0 / 3.0), players);
    }

    /** Plaetze zwischen den Bankreihen fuer {@code n} Engel (vorn zuerst). Auch fuer /fr test spawnpunkte. */
    static List<Location> benchSpots(BossFight fight, int n) {
        List<Location> spots = new ArrayList<>();
        Location c = fight.center();
        if (c == null || n <= 0) return spots;
        World w = c.getWorld();
        int floor = c.getBlockY();
        // AR9: Baenke auf geraden z von PEW_Z0 bis PEW_Z1, |x| 3..8; dazwischen (ungerade z) ist Platz zum Knien
        int z0 = de.patrick.forgottenruins.dimension.CathedralBuilder.pewFirstZ() + 1;
        double[] xs = {5.5, 6.5, 4.5};
        for (int row = 0; spots.size() < n && row < 16; row++) {
            int z = z0 + 2 * row;
            for (int side = -1; side <= 1 && spots.size() < n; side += 2) {
                for (double x : xs) {
                    Location l = fight.standable(w, side * x + (side < 0 ? 1.0 : 0.0), z + 0.5, floor);
                    if (l != null) {
                        l.setYaw(180f);
                        spots.add(l);
                        break;
                    }
                }
            }
        }
        return spots;
    }

    /** So viele Engel stehen schon (Platzindex), damit nachgefuellte die naechsten freien Plaetze nehmen. */
    private int placed;

    /** 0.81: bis auf {@code want} Engel auffuellen; {@code release} = sie kaempfen sofort mit. */
    private void topUpAngels(int want, boolean release) {
        if (want <= this.placed) return;
        List<Location> spots = benchSpots(this.fight, want);
        if (spots.size() <= this.placed) return;
        List<Integer> figures = this.fight.groundFigures(spots.size() - this.placed);
        float bow = (float) c("bow-degrees", 22);
        List<Player> targets = release ? this.fight.participants() : List.of();
        for (int i = this.placed; i < spots.size(); i++) {
            Location l = spots.get(i);
            Servant s = this.fight.manager().servants().spawn(l, StatueKind.ENGEL, figures.get(i - this.placed), null,
                    group(this.fight.kind().id()));
            if (release && !targets.isEmpty()) {
                s.release(targets.get(i % targets.size()));
            } else {
                s.pray(l, 180f, bow);
                if (release && this.speaker != null) s.release(this.speaker);
            }
            this.angels.add(s.body().getUniqueId());
        }
        this.placed = spots.size();
    }

    Stage stage() {
        return this.stage;
    }

    /** Sind die Tore schon zu (ab dem Umdrehen)? */
    boolean committed() {
        return this.stage != Stage.PRAYER;
    }

    Location location() {
        Location l = this.at.clone();
        l.setYaw(this.yaw);
        return l;
    }

    Player speaker() {
        return this.speaker;
    }

    /** Hier betet Ophaniel (goldenes Viereck). */
    Location spot() {
        return this.at.clone();
    }

    /** Fuer /fr boss: kurz, was gerade passiert. */
    String describe() {
        return switch (this.stage) {
            case PRAYER -> "Auftakt: Gebet (" + liveAngels().size() + " Engel)";
            case TURN -> "Auftakt: Ophaniel dreht sich um";
            case SPEECH -> "Auftakt: Rede";
            case COMMAND, DONE -> "Auftakt: Befehl";
        };
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /** @return true, sobald der Befehl gesprochen ist und der Kampf beginnen soll */
    boolean tick(List<Player> players) {
        this.age++;
        if (!this.figure.isValid()) {                                 // Chunk entladen o. ae.: Figur neu aufstellen
            int pose = this.stage == Stage.PRAYER ? OphanielForm.Shape.MENSCH.pose("beten") : this.figure.pose();
            this.figure.spawn(this.at, this.yaw, pose, this.itemFlip);
        }
        switch (this.stage) {
            case PRAYER -> tickPrayer(players);
            case TURN -> tickTurn(players);
            case SPEECH -> tickSpeech(players);
            case COMMAND -> {
                if (tickCommand(players)) {
                    this.stage = Stage.DONE;
                    return true;
                }
            }
            case DONE -> {
                return true;
            }
        }
        this.figure.place(this.at, this.yaw);
        this.figure.tick();
        return false;
    }

    private void tickPrayer(List<Player> players) {
        World w = this.at.getWorld();
        if (this.age % 10 == 0) {                                     // leises Licht ueber den gefalteten Haenden
            w.spawnParticle(Particle.END_ROD, this.at.clone().add(0, 1.6, 0).add(forward().multiply(0.3)), 1, 0.1, 0.15, 0.1, 0.005);
        }
        if (this.age % 80 == 0) {
            w.playSound(this.at, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 0.8f, 0.6f);
            for (Servant s : liveAngels()) {
                w.spawnParticle(Particle.END_ROD, s.body().getLocation().add(0, 2.2, 0), 2, 0.2, 0.2, 0.2, 0.005);
            }
        }
        // 0.81: kommen weitere Spieler dazu, knien mehr Engel in den Baenken
        if (this.age % 20 == 0) topUpAngels(angelsFor(this.fight.nearbyCount()), false);
        // 0.65 (Wunsch 8): 16 s nach dem Betreten steht Ophaniel auf (zusaetzlich auf Wunsch bei Annaeherung)
        if (players.isEmpty()) {
            this.inside = 0;
            return;
        }
        if (++this.inside >= BalanceFile.ticks("bosses.ophaniel.intro.stand-up-seconds", 16)) {
            turnTo(speakerOr(players));
            return;
        }
        double reach = c("trigger-distance", 0);
        if (reach <= 0) return;
        for (Player p : players) {
            Location l = p.getLocation();
            double dx = l.getX() - this.at.getX(), dz = l.getZ() - this.at.getZ();
            if (dx * dx + dz * dz <= reach * reach && Math.abs(l.getY() - this.at.getY()) <= 4) {
                turnTo(p);
                return;
            }
        }
    }

    /** AR18: Ein Spieler ist nah genug – Ophaniel steht auf, dreht sich um, die Tore fallen zu. */
    private void turnTo(Player p) {
        this.speaker = p;
        this.stage = Stage.TURN;
        this.ticks = 0;
        this.figure.pose(OphanielForm.Shape.MENSCH.pose("ansehen"), 24, this.itemFlip);
        this.fight.manager().cathedrals().setGate(this.fight.kind(), true);
        World w = this.at.getWorld();
        w.playSound(this.at, "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.0f, 0.5f);
        w.playSound(this.at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.5f, 0.6f);
        w.spawnParticle(Particle.END_ROD, this.at.clone().add(0, 1.2, 0), 40, 0.6, 0.9, 0.6, 0.04);
    }

    private void tickTurn(List<Player> players) {
        Player p = speakerOr(players);
        if (p != null) turnTowards(p.getLocation(), (float) c("turn-speed", 9));
        if (++this.ticks >= BalanceFile.ticks("bosses.ophaniel.intro.turn-seconds", 1.5)) {
            this.stage = Stage.SPEECH;
            this.ticks = 0;
        }
    }

    // ---------------- Rede ----------------

    static List<String> lines() {
        var bf = BalanceFile.root();
        if (!bf.isSet("bosses.ophaniel.intro.lines")) {
            return List.of("Ihr seid ein Sündiger|der höchsten Form.",
                    "Schlachtet Tier, Villager|und Mobs allerlei.",
                    "Nun wagt Ihr es,|diesen heiligen Raum",
                    "mit eurer Anwesenheit|zu beschmutzen.",
                    "Ich, Ophaniel,|Thronwächter des Herrn,",
                    "werde Euch für|eure Sünden bestrafen.");
        }
        return bf.getStringList("bosses.ophaniel.intro.lines");
    }

    private static int lineTicks(int i) {
        List<Double> secs = BalanceFile.root().getDoubleList("bosses.ophaniel.intro.line-seconds");
        double[] def = {2.0, 2.5, 2.5, 2.5, 2.0, 2.5};
        double s = i < secs.size() ? secs.get(i) : i < def.length ? def[i] : 3.0;
        return (int) Math.round(20 * s);
    }

    private void tickSpeech(List<Player> players) {
        Player p = speakerOr(players);
        if (p != null) turnTowards(p.getLocation(), 6f);
        List<String> lines = lines();
        int t = 0;
        for (int i = 0; i < lines.size(); i++) {
            int len = lineTicks(i);
            if (this.ticks == t) say(lines.get(i), len, i);
            t += len;
        }
        if (++this.ticks > t) startCommand(players);
    }

    /** Ein Satz: Schrift wie bei Satans Intro (hier golden), dazu Klang und eine passende Haltung. */
    private void say(String text, int len, int index) {
        this.fight.speakLine(text, len, false, "bosses.ophaniel.intro", "line-styles", index);   // 0.82.1: Stil aus dem Intro-Editor
        World w = this.at.getWorld();
        w.playSound(this.at, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.6f, 0.6f);
        w.playSound(this.at, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.4f, 0.8f);
        // "Ich, Ophaniel, …": Arme ausbreiten; sonst ansehen
        String pose = text.startsWith("Ich, Ophaniel") ? "heilen" : "ansehen";
        int want = OphanielForm.Shape.MENSCH.pose(pose);
        if (this.figure.pose() != want) this.figure.pose(want, 14, this.itemFlip);
        w.spawnParticle(Particle.END_ROD, this.at.clone().add(0, 1.9, 0), 6, 0.3, 0.2, 0.3, 0.01);
    }

    // ---------------- Befehl ----------------

    /** AR19: Ophaniel erhebt die Hand, die Engel stehen auf und drehen sich zum Spieler. */
    private void startCommand(List<Player> players) {
        this.stage = Stage.COMMAND;
        this.ticks = 0;
        this.figure.pose(OphanielForm.Shape.MENSCH.pose("hand_erheben"), 12, this.itemFlip);
        List<Servant> live = liveAngels();
        for (int i = 0; i < live.size(); i++) {
            Player target = players.isEmpty() ? this.speaker : players.get(i % players.size());
            live.get(i).standAndWatch(target != null ? target : this.speaker);
        }
        this.fight.speakLine(commandLine(), BalanceFile.ticks("bosses.ophaniel.intro.command-seconds", 2.0), true,
                "bosses.ophaniel.intro", "command-style", -1);
        World w = this.at.getWorld();
        w.playSound(this.at, "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.5f, 0.7f);
        w.playSound(this.at, "minecraft:item.trident.thunder", SoundCategory.HOSTILE, 0.7f, 1.4f);
        Location hand = this.at.clone().add(0, 2.4, 0).add(forward().multiply(0.2));
        w.spawnParticle(Particle.FLASH, hand, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        for (Servant s : live) {
            w.spawnParticle(Particle.END_ROD, s.body().getLocation().add(0, 1.2, 0), 12, 0.3, 0.6, 0.3, 0.03);
        }
    }

    static String commandLine() {
        var bf = BalanceFile.root();
        return bf.isSet("bosses.ophaniel.intro.command") ? bf.getString("bosses.ophaniel.intro.command")
                : "Bereinigt diesen |Schandfleck";
    }

    private boolean tickCommand(List<Player> players) {
        Player p = speakerOr(players);
        if (p != null) turnTowards(p.getLocation(), 8f);
        return ++this.ticks >= BalanceFile.ticks("bosses.ophaniel.intro.command-seconds", 2.0);
    }

    /** Kampfbeginn: Engel greifen an (Ziele auf die Spieler verteilt), die Figur geht in den echten Boss ueber. */
    void releaseAngels(List<Player> players) {
        List<Servant> live = liveAngels();
        // 0.81: falls beim Kampfbeginn mehr Spieler da sind als beim Gebet: fehlende Engel springen gleich mit auf
        if (!players.isEmpty()) topUpAngels(angelsFor(players.size()), true);   // neue sind schon losgelassen
        for (int i = 0; i < live.size(); i++) {
            Player target = players.isEmpty() ? this.speaker : players.get(i % players.size());
            live.get(i).release(target);
        }
    }

    /** Nur die Figur entfernen (der Boss steht jetzt an ihrer Stelle). */
    void removeFigure() {
        this.figure.remove();
    }

    /** Alles weg: Figur und noch betende Engel (Abbruch). */
    void remove() {
        this.figure.remove();
        this.fight.manager().servants().removeGroup(group(this.fight.kind().id()));
        this.angels.clear();
    }

    // ---------------- Hilfen ----------------

    private List<Servant> liveAngels() {
        List<Servant> out = new ArrayList<>();
        for (UUID id : this.angels) {
            Servant s = this.fight.manager().servants().get(id);
            if (s != null && s.body().isValid() && !s.body().isDead()) out.add(s);
        }
        return out;
    }

    private Player speakerOr(List<Player> players) {
        if (this.speaker != null && this.speaker.isValid() && !this.speaker.isDead() && players.contains(this.speaker)) {
            return this.speaker;
        }
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.getLocation().distanceSquared(this.at);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best != null) this.speaker = best;
        return best;
    }

    private void turnTowards(Location l, float maxStep) {
        Vector d = l.toVector().subtract(this.at.toVector());
        if (d.getX() * d.getX() + d.getZ() * d.getZ() < 0.01) return;
        float want = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
        float diff = ((want - this.yaw) % 360f + 540f) % 360f - 180f;
        this.yaw += Math.max(-maxStep, Math.min(maxStep, diff));
    }

    private Vector forward() {
        double r = Math.toRadians(this.yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }
}
