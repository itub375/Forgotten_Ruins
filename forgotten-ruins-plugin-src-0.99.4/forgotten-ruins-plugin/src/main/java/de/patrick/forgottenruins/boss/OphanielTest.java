package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Paket 2D (0.62): Testfigur fuer Ophaniels Gestalten Mensch und Loewe ({@code /fr ophaniel ...}), um die Haltungen
 * ohne Kampf anzusehen. Es gibt genau eine Testfigur; sie hat keine Trefferbox und tut nichts. Im Flug (Loewe:
 * flug_oben, flug_unten) hebt sie sich 3 Bloecke in die Luft.
 */
public final class OphanielTest {

    private static OphanielTest current;

    private final OphanielForm.Shape shape;
    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final Location feet;
    private final float yaw;
    private final UUID viewer;
    private BukkitTask task;
    private boolean cycle;
    private int cycleIndex, cycleTick;
    private double dy, wantDy;

    private OphanielTest(OphanielForm.Shape shape, MichaelFigure figure, Location feet, float yaw, boolean itemFlip, Player viewer) {
        this.shape = shape;
        this.figure = figure;
        this.feet = feet.clone();
        this.yaw = yaw;
        this.itemFlip = itemFlip;
        this.viewer = viewer != null ? viewer.getUniqueId() : null;
    }

    /** Testfigur aufstellen (eine vorhandene verschwindet). Null ohne Modell. */
    public static OphanielTest spawn(StatueModels models, OphanielForm.Shape shape, double scale, boolean itemFlip, Location feet,
                                     float yaw, Player viewer) {
        remove();
        MichaelFigure f = OphanielForm.figure(models, shape, scale);
        if (f == null) return null;
        OphanielTest t = new OphanielTest(shape, f, feet, yaw, itemFlip, viewer);
        f.spawn(feet, yaw, shape.pose("bereit"), itemFlip);
        f.eyes(true);
        OphanielForm.transformEffect(feet);
        t.task = Bukkit.getScheduler().runTaskTimer(JavaPlugin.getProvidingPlugin(OphanielTest.class), t::tick, 1L, 1L);
        current = t;
        return t;
    }

    public static OphanielTest current() {
        return current != null && current.figure.isValid() ? current : null;
    }

    public static void remove() {
        if (current == null) return;
        if (current.task != null) current.task.cancel();
        current.figure.remove();
        current = null;
    }

    public OphanielForm.Shape shape() {
        return this.shape;
    }

    /** Eine Haltung zeigen (Durchlauf stoppt); false bei unbekanntem Namen. */
    public boolean pose(String name) {
        int p = this.shape.pose(name);
        if (p < 0) return false;
        this.cycle = false;
        show(p, 10);
        return true;
    }

    /** Alle Haltungen nacheinander, je 2 s. */
    public void cycleAll() {
        this.cycle = true;
        this.cycleIndex = 0;
        this.cycleTick = 0;
        show(0, 10);
    }

    private void show(int pose, int blend) {
        this.figure.pose(pose, blend, this.itemFlip);
        String n = this.shape.poses.get(pose);
        this.wantDy = n.startsWith("flug") ? 3.0 : 0.0;
        actionBar((this.cycle ? "Haltung " + (pose + 1) + "/" + this.shape.poses.size() + ": " : "") + n);
    }

    private void tick() {
        if (!this.figure.isValid()) {
            if (this.task != null) this.task.cancel();
            if (current == this) current = null;
            return;
        }
        if (this.cycle && ++this.cycleTick >= 40) {
            this.cycleTick = 0;
            this.cycleIndex++;
            if (this.cycleIndex >= this.shape.poses.size()) {
                this.cycle = false;
                show(this.shape.pose("bereit"), 10);
            } else {
                show(this.cycleIndex, 10);
            }
        }
        this.dy += Math.max(-0.2, Math.min(0.2, this.wantDy - this.dy));
        this.figure.place(this.feet.clone().add(0, this.dy, 0), this.yaw);
        this.figure.tick();
    }

    private void actionBar(String text) {
        if (this.viewer == null) return;
        Player p = Bukkit.getPlayer(this.viewer);
        if (p != null) p.sendActionBar(Component.text(text, NamedTextColor.GOLD));
    }
}
