package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.statue.StatueKind;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * SH14/SH15 (0.52): Satan sitzt waehrend der Wellen auf seinem Thron, ist nicht angreifbar (nur Figur, keine
 * Trefferbox) und wirft immer wieder TNT, Feuerbaelle oder Teufel in die Arena. Er jubelt und buht mit den Raengen.
 * Nach Welle 6 steht er auf, greift die Keule und springt in die Arena; danach uebernimmt {@link SatanGiant} die Figur.
 * <p>
 * Geworfenes zerstoert keine Bloecke (Markierung {@link #TAG_THROWN}, siehe {@code BossManager#onExplode}).
 * Geworfene Teufel gehoeren zur Gruppe {@link #EXTRA_GROUP} und zaehlen nicht zur Welle.
 */
final class SatanThrone {

    /** Wert der Boss-Markierung an TNT und Feuerbaellen: Explosion ohne Blockschaden. */
    static final String TAG_THROWN = "satan_throw";
    static final String EXTRA_GROUP = "fight:hell:extra";

    private enum Throw { TNT, FIREBALL, DEVIL }

    /** Ein geworfener Teufel im Flug: Koerper wird jeden Tick auf die Bahn gesetzt. */
    private static final class Flight {
        Servant servant;
        Location from, to;
        int tick, length;
        double height;
    }

    private final BossFight fight;
    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final World world;
    private final Location seat;
    private final double floor;
    private final NamespacedKey key;
    private final List<Flight> flights = new ArrayList<>();

    private float yaw;
    private int age;
    // Wurf
    private Throw current;
    private int throwTick;
    private int cooldown;
    private Player aim;
    // Reaktion (Jubel/Buh)
    private int reactTicks;
    private boolean reactCheer;
    // Sprung
    private boolean jumping;
    private int jumpTick;
    private Location jumpFrom, landing;
    private Location pos;
    private List<Player> lastPlayers = List.of();

    SatanThrone(BossFight fight, MichaelFigure figure, boolean itemFlip, Location seat, double floor, NamespacedKey key) {
        this.fight = fight;
        this.figure = figure;
        this.itemFlip = itemFlip;
        this.world = seat.getWorld();
        this.seat = seat.clone();
        this.pos = seat.clone();
        this.floor = floor;
        this.key = key;
        this.yaw = 0f;
        this.cooldown = BalanceFile.ticks("bosses.satan.throne.first-throw-seconds", 4);
        figure.spawn(seat, 0f, SatanFigure.pose("sitzen"), itemFlip);
        figure.partVisible(SatanFigure.TNT_PART, false);
        figure.eyes(true);
        this.world.spawnParticle(Particle.FLAME, seat.clone().add(0, 3, 0), 80, 1.5, 2.5, 1.5, 0.05);
        this.world.spawnParticle(Particle.LARGE_SMOKE, seat.clone().add(0, 3, 0), 40, 1.5, 2.5, 1.5, 0.02);
        this.world.playSound(seat, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 3.0f, 0.4f);
    }

    MichaelFigure figure() {
        return this.figure;
    }

    boolean isValid() {
        return this.figure.isValid();
    }

    boolean jumping() {
        return this.jumping;
    }

    float yaw() {
        return this.yaw;
    }

    Location position() {
        return this.pos.clone();
    }

    /** Jeden Tick. {@code throwing}: darf er werfen (waehrend der Wellen und Pausen dazwischen). Liefert true nach der Landung. */
    boolean tick(List<Player> players, boolean throwing) {
        this.age++;
        this.lastPlayers = players;
        tickFlights();
        if (this.jumping) {
            boolean landed = tickJump();
            this.figure.place(this.pos, this.yaw);
            this.figure.tick();
            return landed;
        }
        // leicht zum naechsten Spieler drehen (im Sitzen hoechstens 35 Grad)
        Player near = nearest(players);
        if (near != null && this.current == null) {
            Vector d = near.getLocation().toVector().subtract(this.seat.toVector()).setY(0);
            if (d.lengthSquared() > 0.01) {
                float want = Math.max(-35f, Math.min(35f, yawOf(d)));
                turnTo(want, 3f);
            }
        }
        if (this.current != null) {
            tickThrow(players);
        } else if (this.reactTicks > 0) {
            this.reactTicks--;
            if (this.reactCheer && this.reactTicks == 23) pose("sitzen", 5);       // lacht: zweimal zucken
            if (this.reactCheer && this.reactTicks == 17) pose("sitzen_zucken", 4);
            if (this.reactTicks == 0) pose("sitzen", 10);
        } else if (throwing && !players.isEmpty() && --this.cooldown <= 0) {
            startThrow(players);
        }
        if (this.age % 60 == 0) {
            this.world.spawnParticle(Particle.SMALL_FLAME, this.seat.clone().add(0, 6.5, 0), 6, 1.2, 1.0, 1.2, 0.01);
        }
        this.figure.place(this.pos, this.yaw);
        this.figure.tick();
        return false;
    }

    // =====================================================================
    // Werfen
    // =====================================================================

    private void startThrow(List<Player> players) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double wt = Math.max(0, BalanceFile.d("bosses.satan.throne.weights.tnt", 40));
        double wf = Math.max(0, BalanceFile.d("bosses.satan.throne.weights.fireball", 40));
        double wd = Math.max(0, BalanceFile.d("bosses.satan.throne.weights.devil", 20));
        int maxExtra = BalanceFile.i("bosses.satan.throne.devil-max-alive", 4);
        if (this.fight.manager().servants().count(EXTRA_GROUP) >= maxExtra) wd = 0;
        double sum = wt + wf + wd;
        if (sum <= 0) {
            this.cooldown = 40;
            return;
        }
        double x = r.nextDouble() * sum;
        this.current = x < wt ? Throw.TNT : x < wt + wf ? Throw.FIREBALL : Throw.DEVIL;
        this.aim = players.get(r.nextInt(players.size()));
        this.throwTick = 0;
        pose("greifen", 10);
        this.figure.partVisible(SatanFigure.TNT_PART, this.current == Throw.TNT);
    }

    /** Ablauf wie in der Vorfuehrung: greifen (0), anschauen (20), ausholen (50), werfen (66), zuruecklehnen (84). */
    private void tickThrow(List<Player> players) {
        this.throwTick++;
        if (this.aim == null || !players.contains(this.aim)) this.aim = nearest(players);
        if (this.aim != null && this.throwTick >= 20) {           // ab dem Anschauen zum Ziel drehen
            Vector d = this.aim.getLocation().toVector().subtract(this.seat.toVector()).setY(0);
            if (d.lengthSquared() > 0.01) turnTo(Math.max(-45f, Math.min(45f, yawOf(d))), 4f);
        }
        switch (this.throwTick) {
            case 20 -> {
                pose("anschauen", 10);
                if (this.current == Throw.TNT) sound("minecraft:entity.tnt.primed", 0.8f, 0.7f);
                else if (this.current == Throw.FIREBALL) sound("minecraft:item.firecharge.use", 1.5f, 0.5f);
                else sound("minecraft:entity.zombie_villager.converted", 1.0f, 0.5f);
            }
            case 50 -> pose("wurf_ausholen", 8);
            case 66 -> pose("wurf", 4);
            case 68 -> release(players);
            case 84 -> pose("sitzen", 12);
            default -> { }
        }
        if (this.throwTick > 20 && this.throwTick < 68 && this.throwTick % 2 == 0) {
            Location h = hand();
            if (this.current == Throw.FIREBALL) {
                this.world.spawnParticle(Particle.FLAME, h, 6, 0.25, 0.25, 0.25, 0.02);
                this.world.spawnParticle(Particle.LAVA, h, 1, 0.2, 0.2, 0.2, 0);
            } else if (this.current == Throw.DEVIL) {
                this.world.spawnParticle(Particle.LARGE_SMOKE, h, 4, 0.3, 0.4, 0.3, 0.01);
                this.world.spawnParticle(Particle.FLAME, h, 2, 0.3, 0.3, 0.3, 0.01);
            }
        }
        if (this.throwTick >= 96) {
            this.current = null;
            int min = BalanceFile.ticks("bosses.satan.throne.throw-pause-seconds.min", 3);
            int max = Math.max(min, BalanceFile.ticks("bosses.satan.throne.throw-pause-seconds.max", 7));
            this.cooldown = min + ThreadLocalRandom.current().nextInt(max - min + 1);
        }
    }

    private void release(List<Player> players) {
        Player t = this.aim != null && this.aim.isValid() ? this.aim : nearest(players);
        this.figure.partVisible(SatanFigure.TNT_PART, false);
        sound("minecraft:entity.witch.throw", 2.0f, 0.5f);
        if (t == null) return;
        switch (this.current) {
            case TNT -> throwTnt(t);
            case FIREBALL -> throwFireball(t);
            case DEVIL -> throwDevil(t);
        }
    }

    /** Ort der rechten Hand beim Wurf (wie in der Vorfuehrung). */
    private Location hand() {
        double r = Math.toRadians(this.yaw);
        Vector fwd = new Vector(-Math.sin(r), 0, Math.cos(r));
        Vector left = new Vector(fwd.getZ(), 0, -fwd.getX());
        return this.pos.clone().add(fwd.multiply(2.2)).add(left.multiply(-1.2)).add(0, 4.6, 0);
    }

    private void mark(Entity e) {
        e.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, TAG_THROWN);
    }

    private void throwTnt(Player t) {
        Location hand = hand();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int n = Math.max(1, BalanceFile.i("bosses.satan.throne.tnt-count", 3));
        double spread = BalanceFile.d("bosses.satan.throne.tnt-spread", 5);
        float power = (float) BalanceFile.d("bosses.satan.throne.tnt-power", 2.5);
        for (int i = 0; i < n; i++) {
            Location target = t.getLocation().add(rnd.nextDouble(-spread, spread), 0, rnd.nextDouble(-spread, spread));
            int flight = 32 + rnd.nextInt(10);
            Vector vel = ballistic(hand, target, flight);
            this.world.spawn(hand, TNTPrimed.class, tnt -> {
                tnt.setFuseTicks(flight + 15 + rnd.nextInt(12));
                tnt.setVelocity(vel);
                tnt.setYield(power);
                tnt.setIsIncendiary(false);
                mark(tnt);
            });
        }
    }

    private void throwFireball(Player t) {
        Location hand = hand();
        Vector dir = t.getEyeLocation().toVector().subtract(hand.toVector());
        if (dir.lengthSquared() < 0.01) return;
        dir.normalize();
        double speed = BalanceFile.d("bosses.satan.throne.fireball-speed", 0.9);
        float power = (float) BalanceFile.d("bosses.satan.throne.fireball-power", 1.5);
        this.world.spawn(hand.clone().add(dir.clone().multiply(1.5)), LargeFireball.class, f -> {
            f.setDirection(dir);
            f.setVelocity(dir.clone().multiply(speed));
            f.setAcceleration(dir.clone().multiply(0.02));
            f.setYield(power);
            f.setIsIncendiary(false);
            mark(f);
        });
        sound("minecraft:entity.ghast.shoot", 2.0f, 0.5f);
    }

    /** Teufel landet ein paar Bloecke neben dem Ziel; fliegt im Bogen und greift danach an. */
    private void throwDevil(Player t) {
        Location to = this.fight.spotNear(t, 3, 7);
        if (to == null) return;
        Location hand = hand();
        var sm = this.fight.manager().servants();   // 0.82: Mischung mit alive-max
        int variant = sm.mixFigures(BossFight.MIX_HELL, "bosses.satan.waves.figures", StatueKind.TEUFEL, 1, 0,
                sm.aliveByVariant(EXTRA_GROUP)).getFirst();
        Servant s = this.fight.manager().servants().spawn(hand, StatueKind.TEUFEL, variant, t, EXTRA_GROUP);
        Flight f = new Flight();
        f.servant = s;
        f.from = hand;
        f.to = to;
        f.length = 22 + (int) Math.min(18, hand.distance(to) * 0.4);
        f.height = 4 + hand.distance(to) * 0.12;
        this.flights.add(f);
    }

    private void tickFlights() {
        for (Iterator<Flight> it = this.flights.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            if (f.servant.body() == null || !f.servant.body().isValid()) {
                it.remove();
                continue;
            }
            f.tick++;
            double x = Math.min(1.0, (double) f.tick / f.length);
            Location l = f.from.clone().add(f.to.clone().subtract(f.from).toVector().multiply(x));
            l.add(0, f.height * 4 * x * (1 - x), 0);
            Vector d = f.to.toVector().subtract(f.from.toVector()).setY(0);
            l.setYaw(yawOf(d));
            f.servant.body().teleport(l);
            f.servant.body().setVelocity(new Vector());
            f.servant.body().setFallDistance(0f);
            if (f.tick % 2 == 0) this.world.spawnParticle(Particle.FLAME, l.clone().add(0, 1, 0), 3, 0.2, 0.3, 0.2, 0.01);
            if (f.tick >= f.length) {
                this.world.spawnParticle(Particle.EXPLOSION, f.to.clone().add(0, 0.3, 0), 1, 0, 0, 0, 0);
                this.world.spawnParticle(Particle.LAVA, f.to.clone().add(0, 0.3, 0), 8, 0.6, 0.1, 0.6, 0);
                this.world.playSound(f.to, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.8f, 1.2f);
                it.remove();
            }
        }
    }

    // =====================================================================
    // Jubel und Buhrufe (mit den Raengen)
    // =====================================================================

    /** Ränge jubeln ({@code cheer}) oder buhen. Mitten im Wurf nur der Klang. */
    void react(boolean cheer) {
        if (this.jumping) return;
        if (cheer) {
            sound("minecraft:entity.ravager.celebrate", 2.5f, 0.5f);
            sound("minecraft:entity.evoker.celebrate", 1.5f, 0.5f);
        } else {
            sound("minecraft:entity.ravager.roar", 2.5f, 0.6f);
        }
        if (this.current != null) return;
        // Jubel: zweimal kurz nach vorn zucken (lacht); Buh: einmal lang, mit Rauch aus den Nuestern
        this.reactCheer = cheer;
        if (cheer) {
            pose("sitzen_zucken", 4);
            this.reactTicks = 30;
        } else {
            pose("sitzen_zucken", 8);
            this.reactTicks = 30;
            this.world.spawnParticle(Particle.LARGE_SMOKE, this.seat.clone().add(0, 7.0, 0), 20, 0.5, 0.3, 0.5, 0.03);
        }
    }

    /** 0.52.2: Intro – Satan spricht (tiefes Grollen) oder lacht (mehrmals). */
    void speak(boolean laugh) {
        if (laugh) {
            react(true);
            for (int i = 0; i < 5; i++) {
                final int k = i;
                this.fight.manager().plugin().getServer().getScheduler().runTaskLater(this.fight.manager().plugin(), () -> {
                    this.world.playSound(this.pos, "minecraft:entity.evoker.celebrate", SoundCategory.HOSTILE, 3.0f, 0.45f + k * 0.02f);
                    this.world.playSound(this.pos, "minecraft:entity.ravager.celebrate", SoundCategory.HOSTILE, 2.0f, 0.5f);
                }, 1L + i * 7L);
            }
            this.reactTicks = 40;
        } else {
            sound("minecraft:entity.wither.ambient", 2.5f, 0.45f);
            sound("minecraft:entity.ravager.ambient", 3.0f, 0.4f);
            if (this.current == null) {
                pose("sitzen_zucken", 10);
                this.reactCheer = false;
                this.reactTicks = 24;
            }
            this.world.spawnParticle(Particle.FLAME, this.seat.clone().add(0, 7.0, 0), 25, 0.4, 0.3, 0.4, 0.02);
        }
    }

    // =====================================================================
    // Sprung (SH15)
    // =====================================================================

    /** Aufstehen, Keule greifen, im Bogen nach {@code landing} springen. */
    void jump(Location landing) {
        if (this.jumping) return;
        this.jumping = true;
        this.jumpTick = 0;
        this.landing = landing.clone();
        this.jumpFrom = this.pos.clone();
        this.current = null;
        this.figure.partVisible(SatanFigure.TNT_PART, false);
    }

    /** aufstehen (0), absprung (26), sprung (42, Flug 30 Ticks), landung (72), bereit (99). */
    private boolean tickJump() {
        this.jumpTick++;
        turnTo(0f, 6f);
        switch (this.jumpTick) {
            case 1 -> {
                pose("aufstehen", 14);
                sound("minecraft:entity.wither.ambient", 2.0f, 0.4f);
            }
            case 26 -> {
                pose("absprung", 8);
                sound("minecraft:entity.ravager.roar", 3.0f, 0.5f);
            }
            case 42 -> {
                pose("sprung", 6);
                sound("minecraft:entity.ender_dragon.flap", 2.0f, 0.5f);
                de.patrick.forgottenruins.dimension.SpectatorManager.cheerNow();   // 0.53.1: Raenge jubeln beim Sprung
            }
            case 72 -> {
                pose("landung", 3);
                SatanGiant.landingQuake(this.landing, this.lastPlayers, null);   // 0.52.2: Beben genau beim Aufsetzen
            }
            case 99 -> pose("bereit", 14);
            default -> { }
        }
        if (this.jumpTick >= 42 && this.jumpTick <= 72) {
            double x = (this.jumpTick - 42) / 30.0;
            double t = x * x * (3 - 2 * x);
            Location l = this.jumpFrom.clone().add(this.landing.clone().subtract(this.jumpFrom).toVector().multiply(t));
            l.add(0, 6 * 4 * t * (1 - t), 0);
            this.pos = l;
        }
        return this.jumpTick >= 112;
    }

    /** Nach der Landung: Figur gehoert jetzt {@link SatanGiant}. Nur noch laufende Wuerfe abschliessen. */
    void detach() {
        for (Flight f : this.flights) {                               // Teufel im Flug sofort landen lassen
            if (f.servant.body() != null && f.servant.body().isValid()) f.servant.body().teleport(f.to);
        }
        this.flights.clear();
    }

    /** Still entfernen (Scheitern, Abschalten). */
    void remove() {
        this.flights.clear();
        this.figure.remove();
    }

    // =====================================================================
    // Hilfen
    // =====================================================================

    private void pose(String name, int blend) {
        int p = SatanFigure.pose(name);
        if (p < 0) return;
        this.figure.pose(p, blend, this.itemFlip);
    }

    private void sound(String key, float volume, float pitch) {
        this.world.playSound(this.pos, key, SoundCategory.HOSTILE, volume, pitch);
    }

    private Player nearest(List<Player> players) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.getLocation().distanceSquared(this.pos);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private void turnTo(float target, float maxStep) {
        float diff = ((target - this.yaw) % 360f + 540f) % 360f - 180f;
        this.yaw += Math.max(-maxStep, Math.min(maxStep, diff));
    }

    private static float yawOf(Vector d) {
        return (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
    }

    /** Anfangsgeschwindigkeit, damit ein TNT (Schwerkraft 0,04, Daempfung 0,98) nach {@code ticks} am Ziel ist. */
    static Vector ballistic(Location from, Location to, int ticks) {
        double drag = 0.98, g = 0.04;
        double sum = 0, vk = 1;
        for (int k = 0; k < ticks; k++) {
            sum += vk;
            vk *= drag;
        }
        double vfall = 0, yfall = 0;
        for (int k = 0; k < ticks; k++) {
            vfall = (vfall - g) * drag;
            yfall += vfall;
        }
        Vector d = to.toVector().subtract(from.toVector());
        return new Vector(d.getX() / sum, (d.getY() - yfall) / sum, d.getZ() / sum);
    }

    double floor() {
        return this.floor;
    }
}
