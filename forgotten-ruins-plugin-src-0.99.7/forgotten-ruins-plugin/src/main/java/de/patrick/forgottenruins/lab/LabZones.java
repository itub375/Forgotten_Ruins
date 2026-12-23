package de.patrick.forgottenruins.lab;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.84 Schadens-Labor: Trefferzonen sichtbar machen. Die Angriffe melden hier genau die Form, die sie beim Zuschlagen
 * pruefen (Kreis, Kegel, Linie, Kugel) – direkt an der Stelle im Code, an der der Treffer berechnet wird. Gezeichnet wird
 * nur fuer Angreifer, die ein Labor beobachtet ({@link #watch}); sonst kostet ein Aufruf nur einen Set-Zugriff.
 */
public final class LabZones {

    private LabZones() {}

    private static final Set<UUID> WATCHED = ConcurrentHashMap.newKeySet();

    private enum Shape { CIRCLE, LINE, CONE, SPHERE, BOX, DISC, BEAM, ANNULUS }

    /** pct: Schaden in Prozent (100 = voll, 60 = abgeschwaecht, 0 = ohne Angabe); label: Beschriftung oder null. */
    private record Zone(UUID owner, Shape shape, World world, Vector a, Vector dir, double r, double len, double angle,
                        long until, int pct, org.bukkit.entity.TextDisplay label) {}

    private static final List<Zone> ZONES = new ArrayList<>();
    private static final java.util.Map<String, Long> LAST_LABEL = new java.util.HashMap<>();
    /** Zonen-Farbe; die Treffer-Markierungen sind rot. */
    private static final Particle.DustOptions EDGE = new Particle.DustOptions(Color.fromRGB(255, 200, 40), 0.9f);
    private static final Particle.DustOptions FILL = new Particle.DustOptions(Color.fromRGB(255, 120, 20), 0.6f);
    private static int keepTicks = 60;

    private static final Set<UUID> PUPPETS = ConcurrentHashMap.newKeySet();

    /** Diese Figur waehlt keine Angriffe selbst (nur auf Befehl im Labor). */
    public static void setPuppet(UUID id, boolean on) {
        if (on) PUPPETS.add(id); else {
            PUPPETS.remove(id);
            ANCHOR.remove(id);
        }
    }

    public static boolean puppet(Entity e) {
        return e != null && !PUPPETS.isEmpty() && PUPPETS.contains(e.getUniqueId());
    }

    /** Fester Platz (mit Blickrichtung) einer Laborfigur. */
    private static final java.util.Map<UUID, Location> ANCHOR = new ConcurrentHashMap<>();

    public static void setAnchor(UUID id, Location at) {
        if (at == null) ANCHOR.remove(id); else ANCHOR.put(id, at.clone());
    }

    public static Location anchor(Entity e) {
        return e == null || ANCHOR.isEmpty() ? null : ANCHOR.get(e.getUniqueId());
    }

    /**
     * Ziel fuer Angriffe einer Laborfigur: statt auf den Spieler gerade nach vorn (Blickrichtung des Ankers), im selben
     * waagrechten Abstand wie der Spieler (2..40 Bloecke), auf seiner Hoehe. Ausserhalb des Labors unveraendert.
     */
    public static Location aim(Entity owner, Location real) {
        if (real == null || !puppet(owner)) return real;
        Location a = anchor(owner);
        Location base = a != null ? a : owner.getLocation();
        double yaw = Math.toRadians(base.getYaw());
        Vector f = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Location me = owner.getLocation();
        double dist = Math.max(2, Math.min(40, Math.hypot(real.getX() - me.getX(), real.getZ() - me.getZ())));
        Location out = base.clone().add(f.multiply(dist));
        out.setY(real.getY());
        out.setYaw(real.getYaw());
        out.setPitch(real.getPitch());
        return out;
    }

    public static void watch(UUID id) {
        WATCHED.add(id);
    }

    public static void unwatch(UUID id) {
        WATCHED.remove(id);
    }

    public static void setKeepTicks(int ticks) {
        keepTicks = Math.max(10, ticks);
    }

    private static boolean on(Entity owner) {
        return owner != null && !WATCHED.isEmpty() && WATCHED.contains(owner.getUniqueId());
    }

    private static void add(Entity owner, Shape s, Location at, Vector dir, double r, double len, double angle) {
        add(owner, s, at, dir, r, len, angle, 0, null);
    }

    private static void add(Entity owner, Shape s, Location at, Vector dir, double r, double len, double angle, int pct,
                            String text) {
        if (!on(owner) || at == null || at.getWorld() == null) return;
        long now = at.getWorld().getGameTime();
        Vector a = at.toVector();
        synchronized (ZONES) {
            // gleiche Zone (z. B. jeden Tick beim Sprint) nicht doppelt
            for (Zone z : ZONES) {
                if (z.owner.equals(owner.getUniqueId()) && z.shape == s && z.world == at.getWorld()
                        && z.a.distanceSquared(a) < 0.36 && Math.abs(z.r - r) < 0.3 && Math.abs(z.len - len) < 0.3) return;
            }
            if (ZONES.size() > 300) ZONES.removeFirst();
            Vector d = dir == null ? null : (s == Shape.DISC || s == Shape.BEAM ? dir.clone().normalize() : dir.clone().setY(0));
            if (d != null && d.lengthSquared() < 1.0E-6) d = new Vector(0, 0, 1);
            else if (d != null) d.normalize();
            org.bukkit.entity.TextDisplay label = null;
            String lk = owner.getUniqueId() + "|" + text;
            if (text != null && now - LAST_LABEL.getOrDefault(lk, -1000L) < 30) text = null;   // Schwung ueber mehrere Ticks: nur eine Beschriftung
            if (text != null) LAST_LABEL.put(lk, now);
            if (text != null) {
                // Beschriftung: bei Ringen am Rand Richtung Sueden (zum Spieler), sonst in der Mitte
                Location lp = s == Shape.ANNULUS ? at.clone().add(0, 0.6, (len + r) / 2) : at.clone().add(0, 0.6, 0);
                if ((s == Shape.CONE || s == Shape.LINE) && d != null) lp = at.clone().add(d.clone().multiply(len * 0.6)).add(0, 0.6, 0);
                int rgb = color(pct).getColor().asRGB();
                final String shown = text;
                label = at.getWorld().spawn(lp, org.bukkit.entity.TextDisplay.class, t -> {
                    t.text(net.kyori.adventure.text.Component.text(shown, net.kyori.adventure.text.format.TextColor.color(rgb)));
                    t.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                    t.setSeeThrough(true);
                    t.setPersistent(false);
                    t.setShadowed(true);
                    t.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                });
            }
            ZONES.add(new Zone(owner.getUniqueId(), s, at.getWorld(), a, d, r, len, angle, now + keepTicks, pct, label));
        }
    }

    /** Waagrechter Kreis um {@code c} (Spieler mit Abstand <= r getroffen). */
    public static void circle(Entity owner, Location c, double r) {
        add(owner, Shape.CIRCLE, c, null, r, 0, 0);
    }

    /** Kreis mit Schadensstufe ({@code pct} %) und Beschriftung (z. B. „16,0 (100 %)“). */
    public static void circle(Entity owner, Location c, double r, int pct, String label) {
        add(owner, Shape.CIRCLE, c, null, r, 0, 0, pct, label);
    }

    /** Kreisring zwischen {@code inner} und {@code outer} mit Schadensstufe – fuer „weiter weg weniger Schaden“. */
    public static void annulus(Entity owner, Location c, double inner, double outer, int pct, String label) {
        add(owner, Shape.ANNULUS, c, null, outer, inner, 0, pct, label);
    }

    /** Ring zwischen {@code inner} und {@code outer} (laufende Druckwelle) – als zwei Kreise. */
    public static void ring(Entity owner, Location c, double inner, double outer) {
        add(owner, Shape.ANNULUS, c, null, outer, Math.max(0, inner), 0);   // die Front der Welle als gefuellter Streifen
    }

    /** Kugel um {@code c} (Abstand im Raum). */
    public static void sphere(Entity owner, Location c, double r) {
        add(owner, Shape.SPHERE, c, null, r, 0, 0);
    }

    /** Streifen ab {@code from} in Richtung {@code dir}: {@code length} lang, {@code halfWidth} zu jeder Seite. */
    public static void line(Entity owner, Location from, Vector dir, double length, double halfWidth) {
        add(owner, Shape.LINE, from, dir, halfWidth, length, 0);
    }

    /** Kegel ab {@code apex} in Richtung {@code dir}: Reichweite {@code range}, halber Oeffnungswinkel in Grad. */
    public static void cone(Entity owner, Location apex, Vector dir, double range, double halfAngleDeg) {
        add(owner, Shape.CONE, apex, dir, range, range, halfAngleDeg);
    }

    /** Kegel mit Schadensstufe und Beschriftung. */
    public static void cone(Entity owner, Location apex, Vector dir, double range, double halfAngleDeg, int pct, String label) {
        add(owner, Shape.CONE, apex, dir, range, range, halfAngleDeg, pct, label);
    }

    /** Quadrat mit halber Kantenlaenge {@code half} um {@code c} (Feuerspur-Felder). */
    public static void box(Entity owner, Location c, double half) {
        add(owner, Shape.BOX, c, null, half, 0, 0);
    }

    /** Scheibe (geworfener Ring): Mittelpunkt, Normale der Ebene, Radius. */
    public static void disc(Entity owner, Location c, Vector normal, double r) {
        add(owner, Shape.DISC, c, normal, r, 0.02, 0);
    }

    /** Strahl ab {@code from} in Richtung {@code dir} (auch schraeg): Laenge und Radius um die Achse. */
    public static void beam(Entity owner, Location from, Vector dir, double length, double radius) {
        add(owner, Shape.BEAM, from, dir, radius, length, 0);
    }

    /** Alle 4 Ticks vom Labor aufgerufen: Zonen zeichnen, abgelaufene entfernen. */
    public static void render() {
        synchronized (ZONES) {
            for (Iterator<Zone> it = ZONES.iterator(); it.hasNext(); ) {
                Zone z = it.next();
                if (z.world.getGameTime() > z.until) {
                    if (z.label != null && z.label.isValid()) z.label.remove();
                    it.remove();
                    continue;
                }
                draw(z);
            }
        }
    }

    public static void clear() {
        synchronized (ZONES) {
            for (Zone z : ZONES) if (z.label != null && z.label.isValid()) z.label.remove();
            ZONES.clear();
        }
    }

    private static final Particle.DustOptions FULL = new Particle.DustOptions(Color.fromRGB(255, 40, 30), 1.0f);
    private static final Particle.DustOptions PART = new Particle.DustOptions(Color.fromRGB(255, 150, 0), 1.0f);
    private static final Particle.DustOptions FILL_FULL = new Particle.DustOptions(Color.fromRGB(230, 50, 40), 0.7f);
    private static final Particle.DustOptions FILL_PART = new Particle.DustOptions(Color.fromRGB(255, 170, 40), 0.7f);
    private static final Particle.DustOptions FILL_ANY = new Particle.DustOptions(Color.fromRGB(255, 220, 80), 0.6f);

    /** Randfarbe je Schadensstufe: rot = voller Schaden, orange = abgeschwaecht, gelb = ohne Stufe. */
    private static Particle.DustOptions color(int pct) {
        return pct >= 100 ? FULL : pct > 0 ? PART : EDGE;
    }

    private static Particle.DustOptions fill(int pct) {
        return pct >= 100 ? FILL_FULL : pct > 0 ? FILL_PART : FILL_ANY;
    }

    /** Rasterabstand der Fuellung: dicht genug zum Sehen, hoechstens ~450 Punkte je Zone. */
    private static double step(double area) {
        return Math.max(0.55, Math.sqrt(Math.max(0.01, area) / 450.0));
    }

    private static void dot(World w, double x, double y, double z, Particle.DustOptions o) {
        w.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, o);
    }

    private static void draw(Zone z) {
        World w = z.world;
        double x = z.a.getX(), y = z.a.getY() + 0.15, zz = z.a.getZ();
        Particle.DustOptions edge = z.pct > 0 ? color(z.pct) : EDGE, inside = fill(z.pct);
        switch (z.shape) {
            case CIRCLE, SPHERE, ANNULUS -> {
                double outer = z.r, inner = z.shape == Shape.ANNULUS ? z.len : 0;
                int n = (int) Math.max(16, Math.min(160, outer * 10));
                for (int i = 0; i < n; i++) {
                    double t = 2 * Math.PI * i / n;
                    dot(w, x + Math.cos(t) * outer, y, zz + Math.sin(t) * outer, edge);
                }
                boolean wave = z.shape == Shape.CIRCLE && z.len > 0;        // laufende Druckwelle: nur Kreis, keine Fuellung
                if (!wave) {
                    double st = step(Math.PI * (outer * outer - inner * inner));
                    for (double dx = -outer; dx <= outer; dx += st) {
                        for (double dz = -outer; dz <= outer; dz += st) {
                            double d2 = dx * dx + dz * dz;
                            if (d2 > outer * outer || d2 < inner * inner) continue;
                            dot(w, x + dx, y, zz + dz, inside);
                        }
                    }
                }
                if (z.shape == Shape.SPHERE) {
                    for (int i = 0; i < n; i++) {
                        double t = 2 * Math.PI * i / n;
                        dot(w, x + Math.cos(t) * outer, z.a.getY() + Math.sin(t) * outer, zz, FILL);
                        dot(w, x, z.a.getY() + Math.sin(t) * outer, zz + Math.cos(t) * outer, FILL);
                    }
                }
            }
            case BOX -> {
                double h = z.r;
                double st = step(4 * h * h);
                for (double dx = -h; dx <= h + 1e-6; dx += st) {
                    for (double dz = -h; dz <= h + 1e-6; dz += st) dot(w, x + dx, y, zz + dz, inside);
                }
                for (double t = -h; t <= h + 1e-6; t += 0.25) {
                    dot(w, x + t, y, zz - h, edge);
                    dot(w, x + t, y, zz + h, edge);
                    dot(w, x - h, y, zz + t, edge);
                    dot(w, x + h, y, zz + t, edge);
                }
            }
            case LINE -> {
                Vector d = z.dir == null ? new Vector(0, 0, 1) : z.dir;
                Vector side = new Vector(-d.getZ(), 0, d.getX());
                for (double t = 0; t <= z.len + 1e-6; t += 0.3) {
                    for (int k = -1; k <= 1; k += 2) {
                        dot(w, x + d.getX() * t + side.getX() * z.r * k, y, zz + d.getZ() * t + side.getZ() * z.r * k, edge);
                    }
                }
                for (double t = -z.r; t <= z.r + 1e-6; t += 0.3) {
                    dot(w, x + side.getX() * t, y, zz + side.getZ() * t, edge);
                    dot(w, x + d.getX() * z.len + side.getX() * t, y, zz + d.getZ() * z.len + side.getZ() * t, edge);
                }
                double st = step(2 * z.r * z.len);
                for (double t = st / 2; t < z.len; t += st) {
                    for (double q = -z.r + st / 2; q < z.r; q += st) {
                        dot(w, x + d.getX() * t + side.getX() * q, y, zz + d.getZ() * t + side.getZ() * q, inside);
                    }
                }
            }
            case CONE -> {
                Vector d = z.dir == null ? new Vector(0, 0, 1) : z.dir;
                double base = Math.atan2(d.getZ(), d.getX());
                double half = Math.toRadians(z.angle);
                for (int k = -1; k <= 1; k += 2) {
                    double t = base + k * half;
                    for (double r = 0; r <= z.r; r += 0.3) dot(w, x + Math.cos(t) * r, y, zz + Math.sin(t) * r, edge);
                }
                int n = (int) Math.max(8, z.r * half * 6);
                for (int i = 0; i <= n; i++) {
                    double t = base - half + 2 * half * i / n;
                    dot(w, x + Math.cos(t) * z.r, y, zz + Math.sin(t) * z.r, edge);
                }
                double st = step(z.r * z.r * half);
                for (double dx = -z.r; dx <= z.r; dx += st) {
                    for (double dz = -z.r; dz <= z.r; dz += st) {
                        double d2 = dx * dx + dz * dz;
                        if (d2 > z.r * z.r || d2 < 0.04) continue;
                        double ang = Math.abs(Math.atan2(Math.sin(Math.atan2(dz, dx) - base), Math.cos(Math.atan2(dz, dx) - base)));
                        if (ang <= half) dot(w, x + dx, y, zz + dz, inside);
                    }
                }
            }
            case DISC, BEAM -> {
                Vector d = z.dir == null ? new Vector(0, 1, 0) : z.dir;
                Vector up = Math.abs(d.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
                Vector u = d.clone().crossProduct(up).normalize(), v = d.clone().crossProduct(u).normalize();
                double cy = z.a.getY();
                if (z.shape == Shape.DISC) {
                    int n = (int) Math.max(16, Math.min(160, z.r * 10));
                    for (int i = 0; i < n; i++) {
                        double t = 2 * Math.PI * i / n;
                        Vector q = u.clone().multiply(Math.cos(t) * z.r).add(v.clone().multiply(Math.sin(t) * z.r));
                        dot(w, x + q.getX(), cy + q.getY(), zz + q.getZ(), edge);
                    }
                    double st = step(Math.PI * z.r * z.r);
                    for (double a1 = -z.r; a1 <= z.r; a1 += st) {
                        for (double a2 = -z.r; a2 <= z.r; a2 += st) {
                            if (a1 * a1 + a2 * a2 > z.r * z.r) continue;
                            Vector q = u.clone().multiply(a1).add(v.clone().multiply(a2));
                            dot(w, x + q.getX(), cy + q.getY(), zz + q.getZ(), inside);
                        }
                    }
                } else {
                    for (double t = 0; t <= z.len; t += 0.5) {
                        for (int i = 0; i < 10; i++) {
                            double a2 = 2 * Math.PI * i / 10;
                            Vector q = d.clone().multiply(t).add(u.clone().multiply(Math.cos(a2) * z.r)).add(v.clone().multiply(Math.sin(a2) * z.r));
                            dot(w, x + q.getX(), cy + q.getY(), zz + q.getZ(), edge);
                        }
                    }
                }
            }
        }
    }
}
