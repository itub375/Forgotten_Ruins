package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** Zahlen fuer den Bosskampf aus balance.yml, Abschnitt {@code bosses}. Bei /fr reload neu gelesen ({@link #load}). */
public final class BossConfig {

    /** So lange (Ticks) nach dem Betreten der Arena, bis sich das Tor schliesst und der Boss erscheint. */
    public int startDelayTicks;
    /** So lange (Ticks) darf die Arena leer sein, bevor der Kampf als gescheitert gilt. */
    public int failGraceTicks;
    /** Pause, bis der Boss nach einer Welle zurueckkehrt (Ticks). */
    public int returnDelayTicks;
    /** Pause zwischen zwei Angriffen je Phase (Ticks), Index 0 = Phase 1. */
    public int[] attackPauseTicks;
    /** Laufgeschwindigkeit je Phase. */
    public double[] speed;
    /** Wellengroesse: Grundzahl und Zuschlag je weiterem Spieler, Index 0 = Welle 1. */
    public int[] waveBase, wavePerPlayer;
    /** 0.29.6: Reihen fuer die Wellen (Abstand von der Mittellinie, Anfang und Ende entlang des Chors). */
    public double lineX, lineZFrom, lineZTo;
    /** Radiusfaktor der Druckwelle bzw. des Feuerrings bei der Rueckkehr. */
    public double returnSlamFactor;
    /** So weit (Bloecke um die Arena-Mitte) sehen Spieler die Bossleiste. */
    public double barRange;

    private Side heaven, hell;
    /** Angriffe und Bewegung des Ophaniel (Phase 6.5). */
    public Ophaniel ophaniel;

    /**
     * Werte des Ophaniel. Zeiten in Ticks, Felder mit drei Werten gelten fuer Phase 1, 2, 3.
     */
    public record Ophaniel(double ringDiameter, double hoverHeight, double[] driftSpeed, int[] teleportTicks,
                           double lightBallDamage, double lightBallSpeed, double waveDamage, double waveRadius,
                           double wheelDamage, double wheelRange, double pillarDamage, int[] pillarCount,
                           int shieldTicks, double gazeDamage, int gazeTicks, double eyesDamage, int eyesTicks,
                           int blindTicks, int pillarWarnTicks, int gazeWindupTicks, int eyesWindupTicks) {
        public int phaseIndex(int phase) {
            return Math.max(0, Math.min(2, phase - 1));
        }
    }

    /** Angriffe und Bewegung des Satans (Phase 6.6). */
    public Satan satan;

    /** Werte des Satans. Zeiten in Ticks, Felder mit drei Werten gelten fuer Phase 1, 2, 3. */
    public static final class Satan {
        public final double scale;
        /** SH11 (0.51): Groesse der neuen Figur (1,0 = Scheitel 7,5 Bloecke). */
        public final double modelScale;
        public final double[] speed;
        public final double clawDamage, clawReach;
        public final double fireballDamage, fireballSpeed;
        public final int[] fireballCount;
        public final double tongueDamage, tongueRange;
        public final int tongueSlowTicks;
        public final double fliesDamage, fliesSpeed;
        public final int[] fliesCount;
        public final int fliesTicks;
        public final double trailLength;
        public final double chargeDamage, chargeSpeed, chargeRange;
        public final int stunTicks;
        public final double stunDamageFactor;
        public final double geyserDamage;
        public final int[] geyserLines;
        public final double geyserLength;
        public final double chainDamage, chainRange, chainPull;
        public final int chainTicks;
        public final int cloudTicks;
        public final double cloudRadius;
        /** Ausholzeiten (Ticks), vorher feste Werte im Code. */
        public final int tongueOutTicks, trailWindupTicks, chargeWindupTicks, chargeLockTicks, geyserWarnTicks, chainWarnTicks;
        public final int swarmHits;

        Satan(ConfigurationSection z) {
            this.scale = z.getDouble("scale", 1.35);
            this.modelScale = z.getDouble("model-scale", 1.0);
            this.speed = toArray(list(z, "speed", List.of(0.27, 0.32, 0.37)));
            this.clawDamage = z.getDouble("claw-damage", 9);
            this.clawReach = z.getDouble("claw-reach", 3.6);
            this.fireballDamage = z.getDouble("fireball-damage", 6);
            this.fireballSpeed = z.getDouble("fireball-speed", 0.55);
            this.fireballCount = toInts(z.getIntegerList("fireball-count"), new int[] {1, 2, 3});
            this.tongueDamage = z.getDouble("tongue-damage", 5);
            this.tongueRange = z.getDouble("tongue-range", 10);
            this.tongueSlowTicks = ticks(z.getDouble("tongue-slow-seconds", 2));
            this.fliesDamage = z.getDouble("flies-damage", 2);
            this.fliesSpeed = z.getDouble("flies-speed", 0.24);
            this.fliesCount = toInts(z.getIntegerList("flies-swarms"), new int[] {2, 3, 4});
            this.fliesTicks = ticks(z.getDouble("flies-seconds", 7));
            this.trailLength = z.getDouble("trail-length", 16);
            this.chargeDamage = z.getDouble("charge-damage", 12);
            this.chargeSpeed = z.getDouble("charge-speed", 0.9);
            this.chargeRange = z.getDouble("charge-range", 26);
            this.stunTicks = ticks(z.getDouble("stun-seconds", 3));
            this.stunDamageFactor = z.getDouble("stun-damage-factor", 1.5);
            this.geyserDamage = z.getDouble("geyser-damage", 8);
            this.geyserLines = toInts(z.getIntegerList("geyser-lines"), new int[] {3, 4, 5});
            this.geyserLength = z.getDouble("geyser-length", 16);
            this.chainDamage = z.getDouble("chain-damage", 4);
            this.chainRange = z.getDouble("chain-range", 20);
            this.chainPull = z.getDouble("chain-pull", 0.55);
            this.chainTicks = ticks(z.getDouble("chain-seconds", 2.5));
            this.cloudTicks = ticks(z.getDouble("cloud-seconds", 6));
            this.cloudRadius = z.getDouble("cloud-radius", 9);
            this.tongueOutTicks = Math.max(1, z.getInt("tongue-windup-ticks", 4));
            this.trailWindupTicks = Math.max(1, z.getInt("trail-windup-ticks", 10));
            this.chargeWindupTicks = Math.max(2, z.getInt("charge-windup-ticks", 22));
            this.chargeLockTicks = Math.max(1, Math.min(this.chargeWindupTicks - 1, z.getInt("charge-lock-ticks", 16)));
            this.geyserWarnTicks = Math.max(1, z.getInt("geyser-warn-ticks", 18));
            this.chainWarnTicks = Math.max(1, z.getInt("chain-warn-ticks", 14));
            this.swarmHits = Math.max(1, z.getInt("flies-hits-to-kill", 2));
        }

        public int idx(int phase) {
            return Math.max(0, Math.min(2, phase - 1));
        }
    }

    /** Werte je Boss. */
    public record Side(double health, double scale, double damageMultiplier, double radiusFactor, int experience) {}

    public BossConfig(FileConfiguration cfg) {
        load(cfg);
    }

    /** Alle Werte (neu) lesen; laufende Bosse behalten ihre Werte bis zum naechsten Erscheinen. */
    public void load(FileConfiguration cfg) {
        ConfigurationSection b = cfg.getConfigurationSection("bosses");
        if (b == null) b = cfg.createSection("bosses");
        this.startDelayTicks = ticks(b.getDouble("start-delay-seconds", 5));
        this.failGraceTicks = ticks(b.getDouble("fail-grace-seconds", 2));
        this.returnDelayTicks = ticks(b.getDouble("return-delay-seconds", 2));
        this.attackPauseTicks = toTicks(list(b, "attack-pause-seconds", List.of(4.0, 2.5, 1.5)));
        this.speed = toArray(list(b, "speed", List.of(0.22, 0.27, 0.32)));
        this.waveBase = new int[] {b.getInt("wave-1.base", 6), b.getInt("wave-2.base", 12)};
        this.wavePerPlayer = new int[] {b.getInt("wave-1.per-extra-player", 0), b.getInt("wave-2.per-extra-player", 0)};
        this.lineX = b.getDouble("wave-lines.x", 6);
        this.lineZFrom = b.getDouble("wave-lines.z-from", -52);
        this.lineZTo = b.getDouble("wave-lines.z-to", -28);
        this.returnSlamFactor = b.getDouble("return-slam-radius-factor", 1.8);
        this.barRange = b.getDouble("bossbar-range", 90);
        this.heaven = side(b, "ophaniel", 1.5);
        ConfigurationSection o = b.getConfigurationSection("ophaniel");
        if (o == null) o = b.createSection("ophaniel");
        this.ophaniel = new Ophaniel(o.getDouble("ring-diameter", 5.2), o.getDouble("hover-height", 2.8),
                toArray(list(o, "drift-speed", List.of(0.06, 0.09, 0.12))),
                toTicks(list(o, "teleport-seconds", List.of(16.0, 12.0, 3.5))),
                o.getDouble("light-ball-damage", 6), o.getDouble("light-ball-speed", 0.45),
                o.getDouble("wave-damage", 6), o.getDouble("wave-radius", 9),
                o.getDouble("wheel-damage", 8), o.getDouble("wheel-range", 18),
                o.getDouble("pillar-damage", 9), toInts(o.getIntegerList("pillar-count"), new int[] {3, 4, 5}),
                ticks(o.getDouble("shield-seconds", 5)),
                o.getDouble("gaze-damage", 4), ticks(o.getDouble("gaze-seconds", 4)),
                o.getDouble("eyes-damage", 3), ticks(o.getDouble("eyes-seconds", 4)),
                ticks(o.getDouble("blind-seconds", 2.5)),
                Math.max(1, o.getInt("pillar-warn-ticks", 30)), Math.max(1, o.getInt("gaze-windup-ticks", 24)),
                Math.max(1, o.getInt("eyes-windup-ticks", 24)));
        this.hell = side(b, "satan", 1.7);
        ConfigurationSection z = b.getConfigurationSection("satan");
        this.satan = new Satan(z != null ? z : b.createSection("satan"));
    }

    public Side side(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? this.heaven : this.hell;
    }

    /** Angriffspause in Phase 1..3. */
    public int pause(int phase) {
        return this.attackPauseTicks[Math.max(0, Math.min(this.attackPauseTicks.length - 1, phase - 1))];
    }

    public double speed(int phase) {
        return this.speed[Math.max(0, Math.min(this.speed.length - 1, phase - 1))];
    }

    private static Side side(ConfigurationSection b, String key, double defScale) {
        return new Side(Math.max(3, b.getDouble(key + ".health", 400)), b.getDouble(key + ".scale", defScale),
                b.getDouble(key + ".damage-multiplier", 1.5), b.getDouble(key + ".radius-factor", 1.4),
                b.getInt(key + ".experience", 200));
    }

    private static List<Double> list(ConfigurationSection b, String path, List<Double> def) {
        List<Double> l = b.getDoubleList(path);
        return l.size() >= 3 ? l : def;
    }

    private static int[] toTicks(List<Double> l) {
        int[] a = new int[3];
        for (int i = 0; i < 3; i++) a[i] = ticks(l.get(i));
        return a;
    }

    private static double[] toArray(List<Double> l) {
        double[] a = new double[3];
        for (int i = 0; i < 3; i++) a[i] = l.get(i);
        return a;
    }

    private static int[] toInts(List<Integer> l, int[] def) {
        if (l.size() < 3) return def;
        return new int[] {l.get(0), l.get(1), l.get(2)};
    }

    private static int ticks(double seconds) {
        return Math.max(1, (int) Math.round(seconds * 20));
    }
}
