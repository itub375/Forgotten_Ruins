package de.patrick.forgottenruins.site;

import org.bukkit.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Ein Bauauftrag in Stufen (Roadmap S1/S4): Gelaende formen, Vorlage(n) setzen, Baeume aufraeumen, dann den Ort
 * anlegen. Jede Stufe arbeitet ein Stueck pro Tick, damit der Server nicht haengt.
 */
final class SiteBuilder {

    private final String name;
    private final List<Predicate<World>> stages = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final Consumer<World> onDone;
    private final World world;
    private int stage;
    private int ticks;
    /** Holz und Laub der Vorlagen: gehoeren zum Bau. */
    final Set<Long> templateWood = new HashSet<>();
    final TerrainShaper shaper;
    final List<TemplatePlacer> placers = new ArrayList<>();
    private TreeCleaner cleaner;
    private final int[] cleanArea;
    private final int yMin, yMax;

    /**
     * @param shaper    Gelaendeformung (oder null)
     * @param cleanArea Bereich fuer den Baum-Aufraeumer (x0, z0, x1, z1)
     */
    SiteBuilder(String name, World world, TerrainShaper shaper, int[] cleanArea, int yMin, int yMax, Consumer<World> onDone) {
        this.name = name;
        this.world = world;
        this.shaper = shaper;
        this.cleanArea = cleanArea;
        this.yMin = yMin;
        this.yMax = yMax;
        this.onDone = onDone;
        if (shaper != null) add("Gelände", shaper::step);
    }

    /** 0.30 (NE1): Materialsatz fuer Vorlagen im Nether (oder null). */
    private NetherPalette palette;

    SiteBuilder palette(NetherPalette p) {
        this.palette = p;
        return this;
    }

    /** Vorlage setzen (nach der Gelaendeformung). */
    SiteBuilder place(StructureTemplate t, Placement p) {
        TemplatePlacer tp = new TemplatePlacer(t, p, this.templateWood, this.palette);
        this.placers.add(tp);
        add(t.name, tp::step);
        return this;
    }

    /** Eigene Stufe (z. B. das Labyrinth des Klosters nach dem Setzen der Vorlage). */
    SiteBuilder stage(String label, Predicate<World> step) {
        add(label, step);
        return this;
    }

    /** Holz einer schon stehenden Vorlage bekanntmachen (alte Orte, die nur neu eingebettet werden). */
    SiteBuilder existing(World w, StructureTemplate t, Placement p) {
        this.templateWood.addAll(TemplatePlacer.woodOf(w, t, p));
        return this;
    }

    /** Zum Schluss: Baeume aufraeumen. */
    SiteBuilder cleanTrees() {
        add("Bäume", w -> {
            if (this.cleaner == null) {
                List<org.bukkit.block.Block> seeds = new ArrayList<>();
                List<org.bukkit.block.Block> leaves = new ArrayList<>();
                if (this.shaper != null) {
                    seeds.addAll(this.shaper.treeSeeds);
                    leaves.addAll(this.shaper.clearedLeaves);
                }
                for (TemplatePlacer tp : this.placers) {
                    seeds.addAll(tp.treeSeeds);
                    leaves.addAll(tp.clearedLeaves);
                }
                this.cleaner = new TreeCleaner(seeds, leaves, this.templateWood, this.cleanArea, this.yMin, this.yMax);
            }
            return this.cleaner.step(w);
        });
        return this;
    }

    private void add(String label, Predicate<World> step) {
        this.labels.add(label);
        this.stages.add(step);
    }

    /** Chunks, die der Auftrag festhaelt (Chunk-Koordinaten), bis er fertig ist. */
    private final java.util.List<long[]> held = new ArrayList<>();
    private org.bukkit.plugin.Plugin owner;

    /** Ein Tick Arbeit. True = alles fertig (und onDone ausgefuehrt). */
    boolean tick() {
        if (this.ticks == 0) hold();
        this.ticks++;
        if (this.ticks % 10 != 1 && !this.ready) return false;
        if (!this.ready) {
            if (!areaLoaded()) return false;                                // warten, bis alles im Hintergrund geladen ist
            this.ready = true;
        }
        while (this.stage < this.stages.size()) {
            if (!this.stages.get(this.stage).test(this.world)) return false;
            this.stage++;
            return false;                                                  // naechste Stufe im naechsten Tick
        }
        this.done = true;
        release();
        this.onDone.accept(this.world);
        return true;
    }

    /**
     * Chunks des Auftrags festhalten, damit kein Teil mittendrin entladen wird. Ein Ticket nur auf schon geladene
     * Chunks (ein Ticket auf einen fehlenden laedt ihn sofort im Hauptthread); fehlende werden im Hintergrund geladen,
     * die Stufen warten so lange.
     */
    private void hold() {
        this.owner = org.bukkit.Bukkit.getPluginManager().getPlugin("ForgottenRuins");
        if (this.owner == null) return;
        int[] a = area();
        for (int x = a[0]; x <= a[2]; x++) {
            for (int z = a[1]; z <= a[3]; z++) {
                final int cx = x, cz = z;
                if (this.world.isChunkLoaded(cx, cz)) {
                    this.world.addPluginChunkTicket(cx, cz, this.owner);
                    this.held.add(new long[] {cx, cz});
                } else {
                    this.world.getChunkAtAsync(cx, cz, true, false).thenAccept(ch -> {
                        if (ch == null || this.done) return;
                        this.world.addPluginChunkTicket(cx, cz, this.owner);
                        this.held.add(new long[] {cx, cz});
                    });
                }
            }
        }
    }

    private int[] area() {
        return this.shaper != null ? this.shaper.chunkArea()
                : new int[] {this.cleanArea[0] >> 4, this.cleanArea[1] >> 4, this.cleanArea[2] >> 4, this.cleanArea[3] >> 4};
    }

    /** Ist die ganze Flaeche des Auftrags geladen? Vorher wird nichts gesetzt (sonst laedt getBlockAt synchron). */
    private boolean areaLoaded() {
        int[] a = area();
        for (int x = a[0]; x <= a[2]; x++) for (int z = a[1]; z <= a[3]; z++) if (!this.world.isChunkLoaded(x, z)) return false;
        return true;
    }

    private boolean done, ready;

    void release() {
        if (this.owner == null) return;
        for (long[] c : this.held) this.world.removePluginChunkTicket((int) c[0], (int) c[1], this.owner);
        this.held.clear();
    }

    World world() {
        return this.world;
    }

    String describe() {
        String now = this.stage < this.labels.size() ? this.labels.get(this.stage) : "fertig";
        return this.name + ": " + now + " (Stufe " + Math.min(this.stage + 1, this.labels.size()) + "/" + this.labels.size()
                + ", " + this.ticks + " Ticks)";
    }

    String summary() {
        return (this.shaper == null ? "" : this.shaper.changed() + " Blöcke Gelände, ")
                + (this.cleaner == null ? "" : this.cleaner.trees() + " Bäume und " + this.cleaner.leaves() + " Laubblöcke entfernt");
    }
}
