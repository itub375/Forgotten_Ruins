package de.patrick.forgottenruins.servant;

import de.patrick.forgottenruins.BalanceFile;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 0.60.1: Der Engelschor auf der Empore singt gemeinsam. Alle Chor-Engel einer Gruppe spielen <b>gleichzeitig
 * dasselbe Lied</b> im selben Takt: ein Dirigent entscheidet, ob Heil- oder Schadens-Lied, spielt jeden Ton einmal
 * (lauter, je mehr Engel mitsingen) und loest die Wirkung einmal je Puls aus. Die Wirkung waechst mit der Zahl der
 * Saenger: Grundwert × (1 + per-extra-singer × (Saenger − 1)).
 *
 * <p>Werte unter {@code bosses.ophaniel.posts.choir-songs}. Die einzelnen Engel zeigen nur die Haltung und Noten.
 */
final class Choir {

    private final ServantManager manager;
    private final String group;
    /** laufendes Lied oder null (Pause). */
    private Servant.Ability song;
    private int ticks;
    private int note;
    private int idle;
    /** Servertick, ab dem das naechste Lied beginnen darf. */
    private int readyAt;

    private static final int[] HEAL_MELODY = {7, 11, 14, 19, 14, 11, 7, 11, 12, 16, 19, 24, 19, 16, 14, 7};
    private static final int[] HARM_MELODY = {6, 6, 9, 6, 5, 5, 2, 5, 6, 9, 13, 12, 6, 5, 2, 1};
    private static final Particle.DustOptions HEAL_DUST = new Particle.DustOptions(Color.fromRGB(150, 255, 150), 1.0f);
    private static final Particle.DustOptions HARM_DUST = new Particle.DustOptions(Color.fromRGB(150, 20, 40), 1.1f);

    Choir(ServantManager manager, String group) {
        this.manager = manager;
        this.group = group;
        this.readyAt = org.bukkit.Bukkit.getCurrentTick() + secTicks("first-delay-seconds", 4);
    }

    private static double val(String key, double def) {
        return BalanceFile.d("bosses.ophaniel.posts.choir-songs." + key, def);
    }

    private static int secTicks(String key, double def) {
        return (int) Math.round(val(key, def) * 20);
    }

    /** @return false, wenn kein Chor-Engel mehr lebt (dann faellt der Dirigent weg) */
    /** 0.65: beim naechsten Tick sofort ein Lied anstimmen (zur Not das Heil-Lied). */
    private boolean forceNext;

    void startNow() {
        this.forceNext = true;
        this.readyAt = 0;
    }

    boolean tick() {
        tickPending();
        List<Servant> singers = this.manager.posted(this.group, "choir");
        if (singers.isEmpty()) return false;
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (this.manager.songsHeld(this.group)) {                     // 0.65: Chor verstummt
            if (this.song != null) for (Servant s : singers) s.choirStop();
            this.song = null;
            this.readyAt = now + 20;
            return true;
        }
        Location c = center(singers);
        if (this.song == null) {
            if (now < this.readyAt) return true;
            Servant.Ability pick = choose(c);
            if (pick == null && this.forceNext) pick = Servant.Ability.HEAL_SONG;
            this.forceNext = false;
            if (pick == null) return true;
            this.song = pick;
            this.ticks = 0;
            this.note = 0;
            this.idle = 0;
            for (Servant s : singers) s.choirSing(pick);
            hear(c, pick == Servant.Ability.HEAL_SONG ? "minecraft:item.goat_horn.sound.1" : "minecraft:item.goat_horn.sound.0",
                    1.0f, pick == Servant.Ability.HEAL_SONG ? 1.25f : 0.8f);
            return true;
        }
        boolean heal = this.song == Servant.Ability.HEAL_SONG;
        for (Servant s : singers) if (!s.choirSinging()) s.choirSing(this.song);     // neu dazugekommene singen mit
        int t = ++this.ticks;
        int beat = Math.max(2, (int) Math.round(val(heal ? "heal-beat-ticks" : "harm-beat-ticks", heal ? 5 : 6)));
        if (t % beat == 0) {
            int[] melody = heal ? HEAL_MELODY : HARM_MELODY;
            int n = melody[this.note % melody.length];
            chord(singers, n, heal, this.note);
            for (Servant s : singers) s.choirNote(n);
            this.note++;
        }
        double radius = heal ? val("heal-radius", 40) : val("harm-radius", 30);
        int pulse = Math.max(5, secTicks(heal ? "heal-pulse-seconds" : "harm-pulse-seconds", heal ? 1.0 : 1.5));
        if (t % pulse == 0) {
            double scale = 1 + val("per-extra-singer", 0.25) * (singers.size() - 1);
            boolean any = heal ? healPulse(c, radius, val("heal", 2) * scale) : harmPulse(singers, c, radius, val("damage", 2) * scale);
            this.idle = any ? 0 : this.idle + pulse;
            ring(c, radius, heal);
        }
        if (t >= secTicks("max-seconds", 20) || this.idle >= secTicks("idle-end-seconds", 3)) {
            for (Servant s : singers) s.choirStop();
            hear(c, "minecraft:item.goat_horn.sound.3", 0.8f, 1.4f);
            int min = secTicks("pause-min-seconds", 12), max = Math.max(min, secTicks("pause-max-seconds", 16));
            this.readyAt = now + min + (max > min ? ThreadLocalRandom.current().nextInt(max - min + 1) : 0);
            this.song = null;
        }
        return true;
    }

    // ---------------- 0.60.2: Klang – mehrere Stimmen, ueberall in der Kathedrale hoerbar ----------------

    /** Verzoegerte Toene (leicht versetzte Einsaetze, damit es nach vielen Saengern klingt). */
    private record Pending(int at, Location from, String sound, float vol, float pitch) {}

    private final java.util.List<Pending> pending = new java.util.ArrayList<>();

    private void tickPending() {
        if (this.pending.isEmpty()) return;
        int now = org.bukkit.Bukkit.getCurrentTick();
        for (java.util.Iterator<Pending> it = this.pending.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.at() > now) continue;
            hear(p.from(), p.sound(), p.vol(), p.pitch());
            it.remove();
        }
    }

    private void later(int delay, Location from, String sound, float vol, float pitch) {
        if (delay <= 0) hear(from, sound, vol, pitch);
        else this.pending.add(new Pending(org.bukkit.Bukkit.getCurrentTick() + delay, from, sound, vol, pitch));
    }

    private static float pitchOf(int n) {
        while (n < 0) n += 12;
        while (n > 24) n -= 12;
        return (float) Math.pow(2.0, (n - 12) / 12.0);
    }

    /**
     * Ein Ton des Chors als Akkord: bis zu vier Stimmen (je nach Zahl der Saenger), jede aus ihrem Teil der Empore,
     * mit leicht versetztem Einsatz. Stimme 0 Melodie (Trompete), 1 Oberstimme (Floete, Oktave hoeher),
     * 2 Harmonie (Terz bzw. Quinte darunter), 3 Bass (jeder zweite Ton).
     */
    private void chord(List<Servant> singers, int n, boolean heal, int index) {
        int parts = Math.max(1, Math.min((int) val("voices", 4), 1 + singers.size() / 3));
        int spread = Math.max(0, (int) val("spread-ticks", 1));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int part = 0; part < parts; part++) {
            Location from = partCenter(singers, part, parts);
            int delay = part == 0 ? 0 : r.nextInt(spread + 1);
            switch (part) {
                case 0 -> later(delay, from, "minecraft:block.note_block.trumpet", 1.0f, pitchOf(n));
                case 1 -> later(delay, from, "minecraft:block.note_block.flute", 0.7f, pitchOf(n + 12));
                case 2 -> later(delay, from, "minecraft:block.note_block.trumpet", 0.6f, pitchOf(n - (heal ? 4 : 3)));
                default -> {
                    if (index % 2 == 0) later(delay, from, heal ? "minecraft:block.note_block.bass" : "minecraft:block.note_block.didgeridoo",
                            0.8f, pitchOf(n - 12));
                }
            }
        }
        if (index % 4 == 0) {                                   // Glocke bzw. tiefes Grollen auf jedem vierten Ton
            Location c = center(singers);
            if (heal) hear(c, "minecraft:block.note_block.bell", 0.5f, pitchOf(n));
            else hear(c, "minecraft:block.note_block.didgeridoo", 0.6f, 0.5f);
        }
    }

    /** Mitte der Saenger einer Stimme: die Saenger werden von links nach rechts auf die Stimmen verteilt. */
    private static Location partCenter(List<Servant> singers, int part, int parts) {
        List<Servant> sorted = new java.util.ArrayList<>(singers);
        sorted.sort(java.util.Comparator.comparingDouble(s -> s.body().getLocation().getX()));
        int from = sorted.size() * part / parts, to = Math.max(from + 1, sorted.size() * (part + 1) / parts);
        return center(sorted.subList(from, Math.min(to, sorted.size())));
    }

    /**
     * Klang fuer jeden Spieler einzeln: aus Richtung des Chors, Lautstaerke nach Abstand. Direkt daneben hoechstens
     * {@code near-volume}, ganz hinten in der Kathedrale noch {@code far-volume}, ab {@code hear-range} nichts mehr.
     * (Minecraft kann einen Klang ueber volume > 1 nur weiter hoerbar machen, nicht leiser in der Naehe, deshalb so.)
     */
    private void hear(Location from, String sound, float partVol, float pitch) {
        // 0.65.1: der Chor ist stumm (die Kampfmusik laeuft); man sieht nur die Noten aus den Haenden der Engel
        if (!BalanceFile.b("bosses.ophaniel.posts.choir-songs.sounds", false)) return;
        double range = val("hear-range", 110), near = val("near-volume", 0.6), far = val("far-volume", 0.15);
        for (Player p : from.getWorld().getPlayers()) {
            Location eye = p.getEyeLocation();
            double d = eye.distance(from);
            if (d > range) continue;
            double t = Math.min(1.0, d / range);
            double vol = (near + (far - near) * Math.sqrt(t)) * partVol;   // nah schnell leiser, dann gleichmaessig
            Location at = from;
            if (d > 6) {                                          // Quelle 5 Bloecke vor dem Spieler in Richtung Chor
                Vector dir = from.toVector().subtract(eye.toVector()).normalize().multiply(5);
                at = eye.clone().add(dir);
            }
            p.playSound(at, sound, SoundCategory.HOSTILE, (float) vol, pitch);
        }
    }

    /** Alle verstummen (Gruppe weg). */
    void stop() {
        for (Servant s : this.manager.posted(this.group, "choir")) s.choirStop();
        this.song = null;
    }

    /** Heil-Lied, wenn ein Engel im Umkreis unter heal-below Leben hat; sonst Schadens-Lied, wenn ein Spieler zu hoeren ist. */
    private Servant.Ability choose(Location c) {
        double hr = val("heal-radius", 40), below = val("heal-below", 0.75);
        for (Servant o : this.manager.servants()) {
            if (!angelNear(o, c, hr)) continue;
            if (o.body().getHealth() < o.maxHealth() * below) return Servant.Ability.HEAL_SONG;
        }
        double r = val("harm-radius", 30);
        for (Player p : c.getWorld().getPlayers()) {
            if (Servant.isFair(p) && p.getLocation().distanceSquared(c) <= r * r * 0.81) return Servant.Ability.HARM_SONG;
        }
        return null;
    }

    private static boolean angelNear(Servant o, Location c, double r) {
        return o.kind() == de.patrick.forgottenruins.statue.StatueKind.ENGEL && !o.isBoss() && o.body().isValid()
                && !o.body().isDead() && o.body().getWorld() == c.getWorld() && o.body().getLocation().distanceSquared(c) <= r * r;
    }

    private boolean healPulse(Location c, double radius, double amount) {
        boolean any = false;
        for (Servant o : this.manager.servants()) {
            if (!angelNear(o, c, radius)) continue;
            double max = o.maxHealth(), h = o.body().getHealth();
            if (h >= max - 0.01) continue;
            o.body().setHealth(Math.min(max, h + amount));
            Location at = o.body().getLocation().add(0, 1.4, 0);
            at.getWorld().spawnParticle(Particle.HEART, at, 2, 0.3, 0.2, 0.3, 0);
            any = true;
        }
        return any;
    }

    /** Schaden einmal je Puls fuer jeden Spieler im Umkreis, den mindestens ein Chor-Engel sieht. */
    private boolean harmPulse(List<Servant> singers, Location c, double radius, double damage) {
        boolean any = false;
        if (!singers.isEmpty()) de.patrick.forgottenruins.lab.LabZones.circle(singers.getFirst().body(), c, radius);   // 0.84 Labor
        for (Player p : c.getWorld().getPlayers()) {
            if (!Servant.isFair(p) || p.getLocation().distanceSquared(c) > radius * radius) continue;
            Servant seer = null;
            for (Servant s : singers) {
                if (s.body().hasLineOfSight(p)) {
                    seer = s;
                    break;
                }
            }
            if (seer == null) continue;
            this.manager.effects().hurt(p, damage, ServantEffects.HOLY_DAMAGE, seer.body());
            p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.0, 0), 8, 0.3, 0.5, 0.3, 0, HARM_DUST);
            any = true;
        }
        return any;
    }

    /** Ring am Kirchenboden unter der Empore, so weit das Lied reicht (Mitte des Chors, Boden darunter). */
    private void ring(Location c, double radius, boolean heal) {
        World w = c.getWorld();
        Location floor = c.clone();
        for (int i = 0; i < 20 && floor.getBlock().isPassable(); i++) floor.add(0, -1, 0);
        floor.add(0, 1.2, 0);
        int n = (int) Math.max(24, radius * 4);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Vector off = new Vector(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            w.spawnParticle(Particle.DUST, floor.clone().add(off), 1, 0, 0.05, 0, 0, heal ? HEAL_DUST : HARM_DUST);
        }
    }

    private static Location center(List<Servant> singers) {
        double x = 0, y = 0, z = 0;
        for (Servant s : singers) {
            Location l = s.body().getLocation();
            x += l.getX();
            y += l.getY();
            z += l.getZ();
        }
        int n = singers.size();
        return new Location(singers.getFirst().body().getWorld(), x / n, y / n + 1.5, z / n);
    }
}
