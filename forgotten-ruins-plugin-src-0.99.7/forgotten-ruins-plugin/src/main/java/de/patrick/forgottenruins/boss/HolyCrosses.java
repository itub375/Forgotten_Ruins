package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paket 2E (AR14, 0.63): Heiliges Kreuz der Menschengestalt.
 * <p>
 * 3 Kreuze plus 1 je Spieler in der Arena fallen aus der Decke (je eines auf jeden Spieler, der Rest daneben).
 * Ein Lichtkreis am Boden warnt vorher. Trifft ein Kreuz einen Seitenbalkon (Querhaus-Plattform) oder Deko, reisst es
 * ein Loch hinein und faellt weiter. Am Kirchenboden bleibt es schraeg stecken, die Steine ringsum wackeln kurz;
 * nach 5 Sekunden loest es sich in Licht auf. Werte unter {@code bosses.ophaniel.forms.mensch.crosses}.
 */
final class HolyCrosses {

    private static final BlockData BEAM = Material.SMOOTH_QUARTZ.createBlockData();
    private static final BlockData GOLD = Material.GOLD_BLOCK.createBlockData();
    private static final Particle.DustOptions GOLD_DUST = new Particle.DustOptions(Color.fromRGB(255, 214, 110), 1.3f);
    /** Masse des Kreuzes (Bloecke): Balken, Querbalken, Hoehe des Querbalkens ueber der Spitze. */
    private static final float BEAM_W = 0.55f, HEIGHT = 4.4f, BAR_W = 2.8f, BAR_Y = 3.0f;

    private static final class Cross {
        final Location at;                 // untere Spitze
        final float yaw;
        final List<BlockDisplay> parts = new ArrayList<>();
        final Set<UUID> hit = new HashSet<>();
        int state;                         // 0 Warnung, 1 Fall, 2 steckt
        int ticks;
        double speed;
        final double groundY;              // Hoehe des Warnkreises
        Quaternionf tilt = new Quaternionf();

        Cross(Location at, double groundY, float yaw) {
            this.at = at;
            this.groundY = groundY;
            this.yaw = yaw;
        }
    }

    private final BossFight fight;
    private final LivingEntity source;
    private final List<Cross> crosses = new ArrayList<>();

    HolyCrosses(BossFight fight, LivingEntity source) {
        this.fight = fight;
        this.source = source;
    }

    private static double cfg(String key, double def) {
        return BalanceFile.d("bosses.ophaniel.forms.mensch.crosses." + key, def);
    }

    boolean active() {
        return !this.crosses.isEmpty();
    }

    /** Kreuze rufen: je eines auf jeden Spieler, die uebrigen zufaellig in der Naehe der Spieler. */
    void call(List<Player> players) {
        if (players.isEmpty()) return;
        int count = (int) Math.round(cfg("base", 3) + cfg("per-player", 1) * players.size());
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Location> spots = new ArrayList<>();
        for (Player p : players) if (spots.size() < count) spots.add(p.getLocation());
        for (int tries = 0; spots.size() < count && tries < 80; tries++) {
            Player p = players.get(r.nextInt(players.size()));
            double a = r.nextDouble() * Math.PI * 2, d = 2.5 + r.nextDouble() * cfg("spread", 7);
            Location l = p.getLocation().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            if (!this.fight.contains(l) || !l.getBlock().isPassable()) continue;
            boolean close = false;
            for (Location s : spots) if (s.distanceSquared(l) < 6) close = true;
            if (!close) spots.add(l);
        }
        for (int i = 0; i < spots.size(); i++) {
            Location s = spots.get(i);
            Cross c = new Cross(new Location(s.getWorld(), s.getBlockX() + 0.5, s.getY(), s.getBlockZ() + 0.5), s.getY(),
                    r.nextFloat() * 360f);
            c.ticks = -i * 3;                                         // leicht versetzt nacheinander
            this.crosses.add(c);
        }
    }

    void tick(List<Player> players) {
        for (Iterator<Cross> it = this.crosses.iterator(); it.hasNext(); ) {
            Cross c = it.next();
            if (step(c, players)) {
                c.parts.forEach(BlockDisplay::remove);
                it.remove();
            }
        }
    }

    void remove() {
        for (Cross c : this.crosses) c.parts.forEach(BlockDisplay::remove);
        this.crosses.clear();
    }

    /** True = fertig. */
    private boolean step(Cross c, List<Player> players) {
        World w = c.at.getWorld();
        c.ticks++;
        if (c.ticks <= 0) return false;
        int warn = (int) Math.round(cfg("warn-ticks", 24));
        double radius = cfg("radius", 3.0);
        if (c.state == 0) {
            if (c.ticks % 2 == 0) {                                   // Warnkreis und Kreuz aus Licht am Boden
                Location g = new Location(w, c.at.getX(), c.groundY + 0.1, c.at.getZ());
                for (int i = 0; i < 18; i++) {
                    double a = Math.PI * 2 * i / 18;
                    w.spawnParticle(Particle.DUST, g.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0, 0, 0, GOLD_DUST);
                }
                double yr = Math.toRadians(c.yaw);
                for (double t = -1.2; t <= 1.2; t += 0.3) {
                    w.spawnParticle(Particle.END_ROD, g.clone().add(-Math.sin(yr) * t, 0, Math.cos(yr) * t), 1, 0, 0, 0, 0);
                }
            }
            if (c.ticks % 8 == 0) w.playSound(c.at, "minecraft:block.note_block.bell", SoundCategory.HOSTILE, 0.9f, 0.6f + c.ticks / (float) warn);
            if (c.ticks >= warn) startFall(c);
            return false;
        }
        if (c.state == 1) {
            c.speed = Math.min(cfg("max-speed", 1.8), c.speed + 0.09);
            double from = c.at.getY(), to = from - c.speed;
            CathedralDamage dmg = this.fight.damage();
            for (int y = (int) Math.floor(from) - 1; y >= (int) Math.floor(to) - 1 && c.state == 1; y--) {
                Block b = w.getBlockAt(c.at.getBlockX(), y, c.at.getBlockZ());
                if (b.isPassable()) continue;
                if (dmg != null && dmg.destroyable(b)) {               // Seitenbalkon oder Deko: Loch hinein, weiter fallen
                    dmg.breakSphere(b.getLocation().add(0.5, 0.5, 0.5), cfg("hole-radius", 1.7), 0.6);
                    c.speed *= 0.75;
                    w.playSound(b.getLocation(), "minecraft:entity.zombie.break_wooden_door", SoundCategory.HOSTILE, 1.2f, 0.6f);
                    continue;
                }
                c.at.setY(y + 1);                                     // fest (Boden, Hauptsaeule): bleibt stecken
                impact(c, players, dmg, y);
            }
            if (c.state == 1) {
                c.at.setY(to);
                hitWhileFalling(c, players);
                place(c, 1);
            }
            if (c.at.getY() < this.fight.center().getY() - 6) return true;
            return false;
        }
        // steckt: nach 5 s in Licht aufloesen
        int stay = (int) Math.round(cfg("stay-seconds", 5) * 20);
        if (c.ticks >= stay) {
            Location mid = c.at.clone().add(0, 1.5, 0);
            w.spawnParticle(Particle.END_ROD, mid, 50, 0.6, 1.5, 0.6, 0.04);
            w.spawnParticle(Particle.DUST, mid, 30, 0.6, 1.5, 0.6, 0, GOLD_DUST);
            w.playSound(mid, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.2f, 0.7f);
            return true;
        }
        if (c.ticks % 10 == 0) w.spawnParticle(Particle.END_ROD, c.at.clone().add(0, 2.5, 0), 2, 0.3, 1.2, 0.3, 0.01);
        return false;
    }

    /** Kreuz erscheint unter der Decke (erster fester, nicht zerstoerbarer Block ueber der Stelle). */
    private void startFall(Cross c) {
        World w = c.at.getWorld();
        CathedralDamage dmg = this.fight.damage();
        int top = (int) c.groundY + 2;
        int max = (int) c.groundY + (int) cfg("max-drop", 34);
        while (top < max) {
            Block b = w.getBlockAt(c.at.getBlockX(), top + 1, c.at.getBlockZ());
            if (!b.isPassable() && (dmg == null || !dmg.destroyable(b))) break;
            top++;
        }
        c.at.setY(Math.max(c.groundY + 3, top + 1 - HEIGHT - 0.2));
        c.state = 1;
        c.ticks = 0;
        Location base = c.at.clone();
        base.setYaw(0);
        base.setPitch(0);
        c.parts.add(display(w, base, BEAM));
        c.parts.add(display(w, base, BEAM));
        c.parts.add(display(w, base, GOLD));
        place(c, 0);
        Location ceil = c.at.clone().add(0, HEIGHT, 0);
        w.spawnParticle(Particle.BLOCK, ceil, 30, 0.8, 0.2, 0.8, 0, w.getBlockAt(ceil.getBlockX(), top + 1, ceil.getBlockZ()).getBlockData());
        w.spawnParticle(Particle.END_ROD, ceil, 20, 0.8, 0.3, 0.8, 0.05);
        w.playSound(ceil, "minecraft:block.chain.break", SoundCategory.HOSTILE, 1.5f, 0.5f);
        w.playSound(ceil, "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 1.0f, 0.5f);
    }

    private static BlockDisplay display(World w, Location at, BlockData data) {
        return w.spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(data);
            e.setTeleportDuration(1);
            e.setViewRange(2.5f);
            e.setBrightness(new Display.Brightness(13, 13));
        });
    }

    /** Teile setzen: Drehung um die untere Spitze (gerade beim Fall, schraeg wenn es steckt). */
    private void place(Cross c, int interp) {
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-c.yaw)).mul(c.tilt);
        Matrix4f beam = new Matrix4f().rotate(q).translate(-BEAM_W / 2, 0, -BEAM_W / 2).scale(BEAM_W, HEIGHT, BEAM_W);
        Matrix4f bar = new Matrix4f().rotate(q).translate(-BAR_W / 2, BAR_Y, -BEAM_W / 2).scale(BAR_W, BEAM_W, BEAM_W);
        float g = BEAM_W + 0.08f;
        Matrix4f gold = new Matrix4f().rotate(q).translate(-g / 2, BAR_Y - 0.04f, -g / 2).scale(g, g, g);
        Matrix4f[] m = {beam, bar, gold};
        Location base = c.at.clone();
        base.setYaw(0);
        base.setPitch(0);
        for (int i = 0; i < c.parts.size(); i++) {
            BlockDisplay d = c.parts.get(i);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(interp);
            d.setTransformationMatrix(m[i]);
            d.teleport(base);
        }
    }

    private void hitWhileFalling(Cross c, List<Player> players) {
        de.patrick.forgottenruins.lab.LabZones.circle(this.source, c.at, Math.sqrt(0.9));                 // 0.84 Labor: fallendes Kreuz
        for (Player p : players) {
            if (c.hit.contains(p.getUniqueId())) continue;
            Location l = p.getLocation();
            double dx = l.getX() - c.at.getX(), dz = l.getZ() - c.at.getZ();
            if (dx * dx + dz * dz > 0.9 || l.getY() > c.at.getY() + HEIGHT || l.getY() + 1.8 < c.at.getY()) continue;
            c.hit.add(p.getUniqueId());
            p.damage(cfg("damage", 8), this.source);
            stun(p);                                                  // 0.65: direkt getroffen -> kurz betaeubt
        }
    }

    private static final org.bukkit.NamespacedKey STUN = new org.bukkit.NamespacedKey("forgotten_ruins", "cross_stun");

    /** 0.65 (Wunsch 6): Wer direkt von einem Kreuz getroffen wird, kann sich {@code stun-seconds} (1 s) nicht bewegen. */
    void stun(Player p) {
        int ticks = (int) Math.round(cfg("stun-seconds", 1.0) * 20);
        if (ticks <= 0) return;
        for (org.bukkit.attribute.Attribute a : new org.bukkit.attribute.Attribute[]{
                org.bukkit.attribute.Attribute.MOVEMENT_SPEED, org.bukkit.attribute.Attribute.JUMP_STRENGTH}) {
            var inst = p.getAttribute(a);
            if (inst == null) continue;
            inst.removeModifier(STUN);
            inst.addTransientModifier(new org.bukkit.attribute.AttributeModifier(STUN, -1.0,
                    org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
        p.setVelocity(new Vector(0, Math.min(0, p.getVelocity().getY()), 0));
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, ticks, 6, false, false, true));
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 2.1, 0), 12, 0.3, 0.1, 0.3, 0.02);
        p.playSound(p.getLocation(), "minecraft:block.anvil.land", SoundCategory.HOSTILE, 0.6f, 1.8f);
        p.showTitle(net.kyori.adventure.title.Title.title(net.kyori.adventure.text.Component.empty(),
                net.kyori.adventure.text.Component.text("Betäubt!", net.kyori.adventure.text.format.TextColor.color(0xFFD86E)),
                net.kyori.adventure.title.Title.Times.times(java.time.Duration.ZERO, java.time.Duration.ofMillis(ticks * 50L),
                        java.time.Duration.ofMillis(150))));
        org.bukkit.Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), () -> unstun(p), ticks);
    }

    static void unstun(Player p) {
        for (org.bukkit.attribute.Attribute a : new org.bukkit.attribute.Attribute[]{
                org.bukkit.attribute.Attribute.MOVEMENT_SPEED, org.bukkit.attribute.Attribute.JUMP_STRENGTH}) {
            var inst = p.getAttribute(a);
            if (inst != null) inst.removeModifier(STUN);
        }
    }

    /** Aufschlag: steckt schraeg im Boden, Steine wackeln, Schaden ringsum. */
    private void impact(Cross c, List<Player> players, CathedralDamage dmg, int blockY) {
        World w = c.at.getWorld();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        c.state = 2;
        c.ticks = 0;
        double embed = cfg("embed", 0.9);
        c.at.setY(blockY + 1 - embed);
        float lean = (float) Math.toRadians(r.nextDouble(cfg("tilt-min", 8), cfg("tilt-max", 26)));
        float axis = (float) (r.nextDouble() * Math.PI * 2);
        c.tilt = new Quaternionf().rotateAxis(lean, (float) Math.cos(axis), 0f, (float) Math.sin(axis));
        place(c, 2);
        Location g = new Location(w, c.at.getX(), blockY + 1, c.at.getZ());
        boolean floor = dmg != null && blockY == dmg.floor() - 1;
        if (dmg != null && floor) dmg.wobble(g, cfg("wobble-radius", 3.6), cfg("wobble-height", 0.22));
        w.spawnParticle(Particle.BLOCK, g.clone().add(0, 0.2, 0), 40, 0.8, 0.1, 0.8, 0, w.getBlockAt(g.getBlockX(), blockY, g.getBlockZ()).getBlockData());
        w.spawnParticle(Particle.END_ROD, g.clone().add(0, 0.5, 0), 25, 0.6, 0.3, 0.6, 0.08);
        w.playSound(g, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 1.4f, 0.5f);
        w.playSound(g, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.8f, 1.3f);
        double radius = cfg("radius", 3.0);
        de.patrick.forgottenruins.lab.LabZones.circle(this.source, g, radius);                            // 0.84 Labor: Einschlag
        de.patrick.forgottenruins.lab.LabZones.circle(this.source, g, cfg("direct-radius", 0.9));        // ... direkt = betaeubt
        for (Player p : players) {
            if (c.hit.contains(p.getUniqueId())) continue;
            Location l = p.getLocation();
            Vector to = l.toVector().subtract(g.toVector());
            if (Math.abs(to.getY()) > 2.5) continue;
            to.setY(0);
            if (to.length() > radius) continue;
            c.hit.add(p.getUniqueId());
            p.damage(cfg("damage", 8), this.source);
            if (to.length() <= cfg("direct-radius", 0.9)) {          // 0.65: genau darunter = direkt getroffen
                stun(p);
                continue;
            }
            Vector push = to.lengthSquared() < 0.01 ? new Vector(0.3, 0, 0) : to.normalize().multiply(0.6);
            p.setVelocity(push.setY(0.35));
        }
    }
}
