package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SH11 (0.51): Testfigur Satans, um Haltungen und Bewegungsablaeufe ohne Kampf anzusehen ({@code /fr satan ...}).
 * Es gibt genau eine Testfigur; sie hat keine Trefferbox und tut nichts. Die Ablaeufe spielen die Haltungen mit
 * den Ueberblendzeiten, die spaeter auch der Kampf benutzt; das TNT ist nur beim Wurf zu sehen, beim Drop und beim
 * Sprung hebt sich die Figur in die Luft.
 */
public final class SatanTest {

    /** Ein Schritt: Haltung, Ueberblendung (Ticks), Halten danach (Ticks), Hoehe ueber dem Standpunkt (Bloecke). */
    public record Step(String pose, int blend, int hold, double dy) {
        Step(String pose, int blend, int hold) {
            this(pose, blend, hold, 0);
        }
    }

    /** Ablaeufe in der Reihenfolge der Befehlsvorschlaege. */
    public static final Map<String, List<Step>> SEQUENCES = new LinkedHashMap<>();

    static {
        SEQUENCES.put("zucken", List.of(new Step("sitzen", 8, 30), new Step("sitzen_zucken", 5, 8),
                new Step("sitzen", 6, 30), new Step("sitzen_zucken", 5, 8), new Step("sitzen", 6, 20)));
        SEQUENCES.put("wurf", List.of(new Step("sitzen", 8, 20), new Step("greifen", 10, 10), new Step("anschauen", 10, 24),
                new Step("wurf_ausholen", 8, 8), new Step("wurf", 4, 16), new Step("sitzen", 12, 20)));
        SEQUENCES.put("aufstehen", List.of(new Step("sitzen", 8, 20), new Step("aufstehen", 14, 10),
                new Step("absprung", 8, 8), new Step("sprung", 6, 10, 3.0), new Step("landung", 6, 20, 0.0),
                new Step("bereit", 14, 20)));
        SEQUENCES.put("laufen", walk());
        SEQUENCES.put("oben", List.of(new Step("bereit", 6, 10), new Step("oben_ausholen", 12, 10),
                new Step("oben_schlag", 4, 24), new Step("bereit", 12, 20)));
        SEQUENCES.put("seite", List.of(new Step("bereit", 6, 10), new Step("seite_ausholen", 12, 10),
                new Step("seite_mitte", 4, 0), new Step("seite_schlag", 4, 22), new Step("bereit", 12, 20)));
        SEQUENCES.put("drop", List.of(new Step("bereit", 6, 10), new Step("absprung", 10, 8),
                new Step("flug_auf", 6, 3, 2), new Step("flug_ab", 6, 3, 4), new Step("flug_auf", 6, 3, 6),
                new Step("flug_ab", 6, 3, 8), new Step("flug_auf", 6, 3, 10), new Step("fallen", 8, 6, 10),
                new Step("fallen", 0, 8, 0), new Step("hocke", 3, 20, 0), new Step("bereit", 16, 20)));
        SEQUENCES.put("feuerstrahl", List.of(new Step("bereit", 6, 10), new Step("feuerstrahl", 10, 50), new Step("bereit", 12, 20)));
        SEQUENCES.put("beschwoerung", List.of(new Step("bereit", 6, 10), new Step("beschwoerung", 14, 50), new Step("bereit", 14, 20)));
        SEQUENCES.put("saugen", List.of(new Step("bereit", 6, 10), new Step("saugen", 12, 50), new Step("bereit", 12, 20)));
        SEQUENCES.put("stampfer", List.of(new Step("bereit", 6, 10), new Step("stampfer_heben", 10, 10),
                new Step("stampfer", 4, 22), new Step("bereit", 12, 20)));
        SEQUENCES.put("heilen", List.of(new Step("bereit", 6, 10), new Step("heilen", 16, 50), new Step("bereit", 16, 20)));
        SEQUENCES.put("tod", List.of(new Step("bereit", 6, 10), new Step("tod_taumeln", 8, 14),       // TP8 (0.68): nur Haltungen
                new Step("tod_knie", 18, 76), new Step("tod_aufbaeumen", 26, 60), new Step("bereit", 16, 20)));
        List<Step> all = new ArrayList<>();
        for (List<Step> seq : SEQUENCES.values()) all.addAll(seq);
        SEQUENCES.put("alle", all);
    }

    private static List<Step> walk() {
        List<Step> l = new ArrayList<>();
        l.add(new Step("bereit", 6, 6));
        for (int i = 0; i < 8; i++) l.add(new Step(i % 2 == 0 ? "schritt_a" : "schritt_b", 6, 0));
        l.add(new Step("bereit", 8, 20));
        return l;
    }

    private static SatanTest current;

    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final Location feet;
    private final float yaw;
    private final UUID viewer;
    private BukkitTask task;
    private List<Step> steps = List.of();
    private String sequenceName;
    private int index, stepTick, stepLength;
    private double fromDy, curDy;
    private boolean cycle;

    private SatanTest(MichaelFigure figure, Location feet, float yaw, boolean itemFlip, Player viewer) {
        this.figure = figure;
        this.feet = feet.clone();
        this.yaw = yaw;
        this.itemFlip = itemFlip;
        this.viewer = viewer != null ? viewer.getUniqueId() : null;
    }

    /** Testfigur an {@code feet} mit Blick {@code yaw} aufstellen (eine vorhandene verschwindet). Null ohne Modell. */
    public static SatanTest spawn(StatueModels models, double scale, boolean itemFlip, Location feet, float yaw, String pose, Player viewer) {
        remove();
        SatanShow.stop();
        MichaelFigure f = SatanFigure.create(models, scale);
        if (f == null) return null;
        SatanTest t = new SatanTest(f, feet, yaw, itemFlip, viewer);
        int p = Math.max(0, SatanFigure.pose(pose));
        f.spawn(feet, yaw, p, itemFlip);
        f.partVisible(SatanFigure.TNT_PART, SatanFigure.holdsTnt(p));
        t.task = Bukkit.getScheduler().runTaskTimer(JavaPlugin.getProvidingPlugin(SatanTest.class), t::tick, 1L, 1L);
        current = t;
        return t;
    }

    public static SatanTest current() {
        return current != null && current.figure.isValid() ? current : null;
    }

    public static void remove() {
        if (current == null) return;
        if (current.task != null) current.task.cancel();
        current.figure.remove();
        current = null;
    }

    /** Eine Haltung zeigen (Ablauf stoppt). */
    public boolean pose(String name) {
        int p = SatanFigure.pose(name);
        if (p < 0) return false;
        this.steps = List.of();
        this.cycle = false;
        show(p, 8);
        moveTo(0);
        return true;
    }

    /** Alle Haltungen nacheinander, je 2 s. */
    public void cycleAll() {
        List<Step> l = new ArrayList<>();
        for (String n : SatanFigure.POSE_NAMES) l.add(new Step(n, 8, 32));
        start("posen", l, true);
    }

    /** Ablauf abspielen; false bei unbekanntem Namen. */
    public boolean sequence(String name) {
        List<Step> seq = SEQUENCES.get(name);
        if (seq == null) return false;
        start(name, seq, false);
        return true;
    }

    private void start(String name, List<Step> steps, boolean cycle) {
        this.sequenceName = name;
        this.steps = steps;
        this.cycle = cycle;
        this.index = -1;
        next();
    }

    private void next() {
        this.index++;
        if (this.index >= this.steps.size()) {
            this.steps = List.of();
            actionBar("Ende: " + this.sequenceName);
            return;
        }
        Step s = this.steps.get(this.index);
        this.stepTick = 0;
        this.stepLength = Math.max(1, s.blend() + s.hold());
        this.fromDy = this.curDy;
        show(SatanFigure.pose(s.pose()), s.blend());
        actionBar((this.cycle ? "Haltung " + (this.index + 1) + "/" + this.steps.size() + ": " : this.sequenceName + ": ") + s.pose());
    }

    private void show(int pose, int blend) {
        if (pose < 0) return;
        this.figure.pose(pose, blend, this.itemFlip);
        this.figure.partVisible(SatanFigure.TNT_PART, SatanFigure.holdsTnt(pose));
        SatanFigure.previewGlow(this.figure, pose);
    }

    private void tick() {
        if (!this.figure.isValid()) {
            if (this.task != null) this.task.cancel();
            if (current == this) current = null;
            return;
        }
        if (!this.steps.isEmpty()) {
            Step s = this.steps.get(this.index);
            this.stepTick++;
            double x = Math.min(1.0, (double) this.stepTick / this.stepLength);
            moveTo(this.fromDy + (s.dy() - this.fromDy) * (x * x * (3 - 2 * x)));
            if (this.stepTick >= this.stepLength) next();
        }
        this.figure.tick();
    }

    private void moveTo(double dy) {
        this.curDy = dy;
        this.figure.place(this.feet.clone().add(0, dy, 0), this.yaw);
    }

    private void actionBar(String text) {
        if (this.viewer == null) return;
        Player p = Bukkit.getPlayer(this.viewer);
        if (p != null) p.sendActionBar(Component.text(text, NamedTextColor.RED));
    }
}
