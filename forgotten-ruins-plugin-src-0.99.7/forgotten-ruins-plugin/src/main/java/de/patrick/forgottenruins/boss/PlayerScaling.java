package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;

import java.util.List;

/**
 * Paket B (0.80): Mehrspieler-Skalierung fuer Satan, Ophaniel, Michael und Behemoth.
 * <p>
 * Statt das Leben selbst zu veraendern (das haengt an vielen Stellen: Phasengrenzen, Verletzungen, Lebensleiste), wird
 * der Schaden <b>an</b> den Boss durch den Lebens-Faktor geteilt – das wirkt genau wie mehr Leben, und die Leiste zeigt
 * weiter den richtigen Anteil. Schaden <b>vom</b> Boss (Schlaege, Strahlen, Wellen, alles mit ihm als Verursacher) wird
 * mit dem Schadens-Faktor malgenommen.
 * <p>
 * Die Faktoren stehen in {@code bosses.player-scaling.<boss>.health} bzw. {@code .damage} als Liste: erster Wert fuer
 * 1 Spieler, zweiter fuer 2 Spieler, … – bei mehr Spielern gilt der letzte Wert. Gezaehlt werden Spieler im Ueberleben-
 * oder Abenteuermodus im Umkreis {@code radius} um den Boss.
 */
public final class PlayerScaling implements Listener {

    private final BossManager manager;
    private final NamespacedKey keyMichael;

    PlayerScaling(JavaPlugin plugin, BossManager manager) {
        this.manager = manager;
        this.keyMichael = new NamespacedKey(plugin, "michael");
    }

    /** Welcher Boss ist das? satan, ophaniel, michael, behemoth – oder null. */
    private String bossOf(Entity e) {
        if (e == null) return null;
        String lab = de.patrick.forgottenruins.lab.DamageLab.miniBossOf(e);   // 0.84: Mini-Boss im Labor
        if (lab != null) return lab;
        BossFight f = this.manager.fightOfEntity(e);
        if (f != null) return f.kind() == DimensionKind.HELL ? "satan" : "ophaniel";
        if (e.getPersistentDataContainer().has(this.keyMichael)) {
            return e.getWorld().getEnvironment() == World.Environment.NETHER ? "behemoth" : "michael";
        }
        return null;
    }

    private static int players(Entity boss) {
        double r = BalanceFile.d("bosses.player-scaling.radius", 64);
        int n = 0;
        for (Player p : boss.getWorld().getPlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
            if (p.getLocation().distanceSquared(boss.getLocation()) <= r * r) n++;
        }
        return Math.max(1, n);
    }

    /**
     * 0.83 (Tabelle 09.12.): {@code base} x (1 + {@code factor} x (Spieler - 1)), kaufmaennisch gerundet
     * (z. B. 8 Teufel, +25 %, 3 Spieler: 12; 6 Engel, +1/3, 2 Spieler: 8).
     */
    static int scaled(int base, double factor, int players) {
        return Math.max(0, (int) Math.floor(base * (1 + factor * Math.max(0, players - 1)) + 0.5 + 1e-9));
    }

    public static double factor(String boss, String what, int players) {
        if (!BalanceFile.b("bosses.player-scaling.enabled", true)) return 1.0;
        if (what.equals("health")) {
            // 0.83: Leben wie in Patricks Tabelle – Grundleben x (1 + Faktor x weitere Spieler); Bosse +50 %, Mini-Bosse +25 %
            String key = boss.equals("satan") || boss.equals("ophaniel")
                    ? "bosses.player-scaling.boss-health-per-extra-player"
                    : "bosses.player-scaling.mini-boss-health-per-extra-player";
            if (BalanceFile.root().isSet(key)) {
                return 1 + BalanceFile.d(key, 0) * Math.max(0, players - 1);
            }
        }
        List<Double> list = BalanceFile.root().getDoubleList("bosses.player-scaling." + boss + "." + what);
        if (list.isEmpty()) return 1.0;
        double f = list.get(Math.min(list.size(), players) - 1);
        return f > 0 ? f : 1.0;
    }

    /**
     * Treffer auf den Boss: durch den Lebens-Faktor teilen.
     * <p>
     * 0.99.2: Vorher lief das hier auf HIGH – andere Listener auf derselben Stufe (Michael/Behemoth: Waffenschaden,
     * Beelzebubs Fliegen, …) setzten den Schaden danach neu und hoben die Skalierung wieder auf. Jetzt rufen die
     * Boss-Listener {@link #scaleHit} selbst als letzten Schritt auf; hier bleibt nur noch das Labor.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBossHit(EntityDamageEvent event) {
        if (de.patrick.forgottenruins.lab.DamageLab.miniBossOf(event.getEntity()) == null) return;
        scaleHit(event, de.patrick.forgottenruins.lab.DamageLab.miniBossOf(event.getEntity()));
    }

    /** 0.99.2: Schaden an {@code boss} durch den Lebens-Faktor teilen (letzter Schritt vor dem Abzug). */
    public static void scaleHit(EntityDamageEvent event, String boss) {
        var c = event.getCause();
        if (boss == null || c == EntityDamageEvent.DamageCause.KILL || c == EntityDamageEvent.DamageCause.VOID) return;
        double f = factor(boss, "health", players(event.getEntity()));
        if (f != 1.0) event.setDamage(event.getDamage() / f);
    }

    /** 0.99.2: Anzeige fuer die Lebensleiste, z. B. " – 2 Spieler: Leben ×1,5" (leer bei einem Spieler). */
    public static String barSuffix(Entity boss, String name) {
        int n = players(boss);
        double f = factor(name, "health", n);
        if (n <= 1 || f == 1.0) return "";
        return " – " + n + " Spieler: Leben ×" + String.format(java.util.Locale.GERMANY, "%.2f", f).replaceAll("0+$", "").replaceAll(",$", "");
    }

    /** 0.99.2: Anzahl Spieler fuer die Skalierung (z. B. fuer die Diener-Wellen). */
    public static int playersNear(Entity boss) {
        return players(boss);
    }

    /** Treffer vom Boss auf einen Spieler: mit dem Schadens-Faktor malnehmen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Entity src = event.getDamager();
        if (src instanceof Projectile pr) {
            ProjectileSource shooter = pr.getShooter();
            if (shooter instanceof Entity e) src = e;
        }
        String boss = bossOf(src);
        if (boss == null) {
            Entity cause = event.getDamageSource().getCausingEntity();
            if (cause != null && cause != src) {
                src = cause;
                boss = bossOf(cause);
            }
        }
        if (boss == null) return;
        double f = factor(boss, "damage", players(src));
        if (f != 1.0) event.setDamage(event.getDamage() * f);
    }
}
