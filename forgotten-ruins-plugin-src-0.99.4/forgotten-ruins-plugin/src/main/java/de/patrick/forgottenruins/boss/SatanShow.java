package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * SH11 (0.51): Testkampf als Vorfuehrung ({@code /fr satan testkampf}). Satan sitzt auf dem Thron, wirft dreimal TNT,
 * steht auf, springt in die Arena und zeigt jeden Angriff zweimal mit Pausen dazwischen. Nur Figur, Bewegung, echtes
 * TNT (ohne Blockschaden, das Kolosseum ist geschuetzt) und einfache Klaenge/Partikel; die eigentlichen Angriffseffekte
 * und der Schaden kommen mit Paket 1E/1F. Solange die Vorfuehrung laeuft, startet der normale Kampf in der Hoelle nicht.
 */
public final class SatanShow {

    /** Ein Schritt: optional Haltung, Bewegung zu {@code to} (mit Bogenhoehe), Aktion zu Beginn, zum Spieler drehen. */
    private static final class Step {
        String pose;
        int blend, hold;
        Location to;
        double arc;
        boolean walk, face;
        Runnable onStart;
        String label;
    }

    private static SatanShow current;

    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final UUID player;
    private final World world;
    private final double floor;
    private final List<Step> steps = new ArrayList<>();
    private BukkitTask task;
    private int index = -1, stepTick, stepLength;
    private Location pos, from;
    private float yaw;
    private int walkTicks;
    private boolean walkToggle;
    private int missing;

    private SatanShow(MichaelFigure figure, boolean itemFlip, Player player, Location throne, double floor) {
        this.figure = figure;
        this.itemFlip = itemFlip;
        this.player = player.getUniqueId();
        this.world = throne.getWorld();
        this.floor = floor;
        this.pos = throne.clone();
        this.yaw = 0f;
    }

    /** Laeuft gerade eine Vorfuehrung? Dann startet der normale Kampf in der Hoelle nicht. */
    public static boolean active() {
        return current != null;
    }

    public static void stop() {
        if (current == null) return;
        if (current.task != null) current.task.cancel();
        current.figure.remove();
        current = null;
    }

    /**
     * Vorfuehrung starten. {@code throne}: Standpunkt auf dem Thron (Fuesse auf dem Podest), {@code floor}: Hoehe des
     * Arenabodens (Fuesse). Gibt false zurueck, wenn das Modell fehlt.
     */
    public static boolean start(StatueModels models, double scale, boolean itemFlip, Player p, Location throne, double floor) {
        stop();
        SatanTest.remove();
        MichaelFigure f = SatanFigure.create(models, scale);
        if (f == null) return false;
        SatanShow s = new SatanShow(f, itemFlip, p, throne, floor);
        s.script();
        f.spawn(throne, 0f, SatanFigure.pose("sitzen"), itemFlip);
        f.partVisible(SatanFigure.TNT_PART, false);
        current = s;
        s.task = Bukkit.getScheduler().runTaskTimer(JavaPlugin.getProvidingPlugin(SatanShow.class), s::tick, 1L, 1L);
        return true;
    }

    // =====================================================================
    // Drehbuch
    // =====================================================================

    private Step add(String pose, int blend, int hold) {
        Step s = new Step();
        s.pose = pose;
        s.blend = blend;
        s.hold = hold;
        this.steps.add(s);
        return s;
    }

    private void pause(int ticks, String label) {
        Step s = add("bereit", 10, ticks);
        s.face = true;
        s.label = label;
    }

    private Location ground(double x, double z) {
        return new Location(this.world, x, this.floor, z);
    }

    private void script() {
        Location throne = this.pos.clone();
        Location landing = ground(0.5, -15.5);                     // Sand zwischen Thron-Bastion und Lavaloch
        Location inLava = ground(0.5, 0.5).add(0, -6, 0);           // Mitte der Grube auf dem Grund, Lava bis zu den Hueften

        Step s = add("sitzen", 8, 50);
        s.label = "Satan, Herrscher der Unterwelt";
        s.onStart = () -> {
            Player p = viewer();
            if (p != null) p.showTitle(Title.title(Component.text("Satan", NamedTextColor.DARK_RED),
                    Component.text("Herrscher der Unterwelt (Vorführung)", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2500), Duration.ofMillis(800))));
            sound("minecraft:entity.wither.spawn", 0.7f, 0.5f);
        };
        // dreimal TNT werfen (je drei Bloecke, seitlich geworfen)
        for (int i = 1; i <= 3; i++) {
            Step g = add("greifen", 10, 10);
            g.label = "TNT-Wurf " + i + "/3";
            add("anschauen", 10, 20).onStart = () -> sound("minecraft:entity.tnt.primed", 0.6f, 0.7f);
            add("wurf_ausholen", 8, 8);
            add("wurf", 4, 14).onStart = this::throwTnt;
            add(i == 2 ? "sitzen_zucken" : "sitzen", 12, i == 3 ? 30 : 40);
        }
        // aufstehen, Keule greifen, in die Arena springen
        add("aufstehen", 14, 12).label = "steht auf";
        Step a = add("absprung", 8, 8);
        a.onStart = () -> sound("minecraft:entity.ravager.roar", 1.5f, 0.6f);
        Step j = add("sprung", 6, 24);
        j.to = landing;
        j.arc = 6;
        j.label = "Sprung in die Arena";
        Step l = add("landung", 3, 24);
        l.onStart = () -> quake(this.pos, 1.0f);
        add("bereit", 14, 30).face = true;

        // jeden Angriff zweimal, mit Pausen
        String[] attacks = {"oben", "seite", "drop", "feuerstrahl", "beschwoerung", "saugen", "stampfer", "heilen"};
        String[] names = {"1 Schlag von oben", "2 Seitenschlag", "3 Drop", "4 Feuerstrahl", "5 Beschwörung", "6 Ransaugen",
                "7 Stampfer", "8 Lava-Heilung"};
        for (int k = 0; k < attacks.length; k++) {
            for (int r = 1; r <= 2; r++) {
                String label = names[k] + " (" + r + "/2)";
                switch (attacks[k]) {
                    case "oben" -> {
                        attack("oben_ausholen", 12, 12, label);
                        add("oben_schlag", 4, 26).onStart = () -> quake(front(3.5), 0.8f);
                    }
                    case "seite" -> {
                        attack("seite_ausholen", 12, 12, label);
                        add("seite_mitte", 4, 0).onStart = () -> sound("minecraft:entity.player.attack.sweep", 1.5f, 0.5f);
                        add("seite_schlag", 4, 24);
                    }
                    case "drop" -> {
                        attack("absprung", 10, 8, label);
                        double y0 = 0;
                        for (int b = 0; b < 5; b++) {
                            Step f = add(b % 2 == 0 ? "flug_auf" : "flug_ab", 6, 3);
                            f.to = landing.clone().add(0, y0 += 2, 0);
                            f.onStart = () -> sound("minecraft:entity.ender_dragon.flap", 1.2f, 0.6f);
                        }
                        add("fallen", 8, 6);
                        Step fall = add("fallen", 0, 8);
                        fall.to = landing;
                        add("hocke", 3, 22).onStart = () -> quake(this.pos, 1.4f);
                    }
                    case "feuerstrahl" -> {
                        attack("feuerstrahl", 10, 0, label);
                        Step hold = add("feuerstrahl", 0, 50);
                        hold.face = true;                            // dreht sich mit dem Spieler
                        hold.onStart = () -> sound("minecraft:item.firecharge.use", 1.5f, 0.6f);
                    }
                    case "beschwoerung" -> {
                        attack("beschwoerung", 14, 50, label);
                        this.steps.getLast().onStart = () -> {
                            sound("minecraft:entity.evoker.prepare_summon", 2.0f, 0.5f);
                            quake(this.pos, 0.6f);
                        };
                    }
                    case "saugen" -> {
                        attack("saugen", 12, 50, label);
                        this.steps.getLast().onStart = () -> sound("minecraft:entity.warden.sonic_charge", 1.5f, 0.6f);
                    }
                    case "stampfer" -> {
                        attack("stampfer_heben", 10, 10, label);
                        add("stampfer", 4, 22).onStart = () -> quake(front(2.0), 0.6f);
                    }
                    case "heilen" -> {
                        Step w = add("schritt_a", 6, 50);
                        w.to = inLava;
                        w.walk = true;
                        w.label = label + ": läuft in die Lava";
                        add("heilen", 16, 60).onStart = () -> sound("minecraft:block.lava.ambient", 2.0f, 0.5f);
                        Step back = add("schritt_a", 16, 50);
                        back.to = landing;
                        back.walk = true;
                    }
                    default -> { }
                }
                pause(r == 1 ? 50 : 80, r == 1 ? "Pause" : "Pause, gleich: nächster Angriff");
            }
        }
        add("bereit", 10, 40).label = "Ende der Vorführung (/fr satan weg)";
    }

    /** Erster Schritt eines Angriffs: zum Spieler drehen. */
    private void attack(String pose, int blend, int hold, String label) {
        Step s = add(pose, blend, hold);
        s.face = true;
        s.label = label;
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    private Player viewer() {
        Player p = Bukkit.getPlayer(this.player);
        return p != null && p.isOnline() && p.getWorld() == this.world ? p : null;
    }

    private void next() {
        this.index++;
        if (this.index >= this.steps.size()) {
            if (this.task != null) this.task.cancel();            // Figur bleibt stehen, bis /fr satan weg
            return;
        }
        Step s = this.steps.get(this.index);
        this.stepTick = 0;
        this.stepLength = Math.max(1, s.blend + s.hold);
        this.from = this.pos.clone();
        int p = SatanFigure.pose(s.pose);
        if (p >= 0 && !s.walk) {
            this.figure.pose(p, s.blend, this.itemFlip);
            this.figure.partVisible(SatanFigure.TNT_PART, SatanFigure.holdsTnt(p));
            SatanFigure.previewGlow(this.figure, p);
        }
        if (s.onStart != null) s.onStart.run();
        if (s.label != null) {
            Player v = viewer();
            if (v != null) v.sendActionBar(Component.text(s.label, NamedTextColor.RED));
        }
    }

    private void tick() {
        Player v = viewer();
        if (!this.figure.isValid() || (v == null && ++this.missing > 200)) {   // Spieler weg (10 s Spielraum fuers Teleportieren)
            stop();
            return;
        }
        if (v == null) return;
        this.missing = 0;
        if (this.index < 0) next();
        if (this.index >= this.steps.size()) return;
        Step s = this.steps.get(this.index);
        this.stepTick++;
        double x = Math.min(1.0, (double) this.stepTick / this.stepLength);
        double t = x * x * (3 - 2 * x);
        if (s.to != null) {
            double tt = s.walk ? x : t;
            Location l = this.from.clone().add(s.to.clone().subtract(this.from).toVector().multiply(tt));
            if (s.arc > 0) l.add(0, s.arc * 4 * tt * (1 - tt), 0);
            this.pos = l;
            Vector d = s.to.toVector().subtract(this.from.toVector()).setY(0);
            if (s.walk && d.lengthSquared() > 0.01) turnTo(yawOf(d), 20f);
            if (s.walk && ++this.walkTicks >= 7) {                   // Schritte im Wechsel
                this.walkTicks = 0;
                this.walkToggle = !this.walkToggle;
                this.figure.pose(SatanFigure.pose(this.walkToggle ? "schritt_a" : "schritt_b"), 7, this.itemFlip);
                this.world.playSound(this.pos, "minecraft:entity.ravager.step", SoundCategory.HOSTILE, 1.0f, 0.6f);
            }
        }
        if (s.face) {
            Vector d = v.getLocation().toVector().subtract(this.pos.toVector()).setY(0);
            if (d.lengthSquared() > 0.01) turnTo(yawOf(d), 6f);
        }
        this.figure.place(this.pos, this.yaw);
        this.figure.tick();
        if (this.stepTick >= this.stepLength) next();
    }

    private static float yawOf(Vector d) {
        return (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
    }

    private void turnTo(float target, float maxStep) {
        float diff = ((target - this.yaw) % 360f + 540f) % 360f - 180f;
        this.yaw += Math.max(-maxStep, Math.min(maxStep, diff));
    }

    /** Punkt {@code dist} Bloecke vor Satan auf dem Boden. */
    private Location front(double dist) {
        double r = Math.toRadians(this.yaw);
        return this.pos.clone().add(-Math.sin(r) * dist, 0, Math.cos(r) * dist);
    }

    // =====================================================================
    // Effekte (nur zur Orientierung; die echten kommen mit 1E/1F)
    // =====================================================================

    private void sound(String key, float volume, float pitch) {
        this.world.playSound(this.pos, key, SoundCategory.HOSTILE, volume, pitch);
    }

    private void quake(Location at, float strength) {
        this.world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.2f * strength, 0.5f);
        this.world.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.3, 0), (int) (3 * strength) + 1, 1.0, 0.2, 1.0, 0);
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at.clone().add(0, 0.3, 0), (int) (20 * strength), 2.0, 0.3, 2.0, 0.02);
        Player v = viewer();
        if (v != null && v.getLocation().distanceSquared(at) < 30 * 30 && v.isOnGround()) {
            v.setVelocity(v.getVelocity().add(new Vector(0, 0.25 * strength, 0)));   // kleiner Ruck als Beben
        }
    }

    /** Drei TNT-Bloecke seitlich nach vorn in Richtung Spieler (verteilt), Zuender so, dass sie nach der Landung hochgehen. */
    private void throwTnt() {
        Player v = viewer();
        if (v == null) return;
        double r = Math.toRadians(this.yaw);
        Vector fwd = new Vector(-Math.sin(r), 0, Math.cos(r));
        Vector left = new Vector(fwd.getZ(), 0, -fwd.getX());
        Location hand = this.pos.clone().add(fwd.clone().multiply(2.2)).add(left.clone().multiply(-1.2)).add(0, 4.6, 0);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < 3; i++) {
            Location target = v.getLocation().add(rnd.nextDouble(-5, 5), 0, rnd.nextDouble(-5, 5));
            int flight = 32 + rnd.nextInt(10);
            Vector vel = ballistic(hand, target, flight);
            this.world.spawn(hand, TNTPrimed.class, tnt -> {
                tnt.setFuseTicks(flight + 15 + rnd.nextInt(12));
                tnt.setVelocity(vel);
                tnt.setYield(2.5f);
            });
        }
        sound("minecraft:entity.witch.throw", 2.0f, 0.5f);
    }

    /** Anfangsgeschwindigkeit, damit ein TNT (Schwerkraft 0,04, Daempfung 0,98) nach {@code ticks} am Ziel ist. */
    private static Vector ballistic(Location from, Location to, int ticks) {
        double drag = 0.98, g = 0.04;
        double sum = 0, gsum = 0, vk = 1;
        for (int k = 0; k < ticks; k++) {
            sum += vk;                                                  // Weg je Anfangsgeschwindigkeit
            vk *= drag;
        }
        double vfall = 0, yfall = 0;
        for (int k = 0; k < ticks; k++) {
            vfall = (vfall - g) * drag;
            yfall += vfall;
        }
        gsum = yfall;
        Vector d = to.toVector().subtract(from.toVector());
        return new Vector(d.getX() / sum, (d.getY() - gsum) / sum, d.getZ() / sum);
    }
}
