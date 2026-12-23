package de.patrick.forgottenruins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Roadmap G1: Testmodus fuer Spieler. Wer ihn an hat, bleibt im Ueberlebensmodus (Statuen, Diener und Bosse greifen
 * ihn ganz normal an und er zaehlt als Teilnehmer), nimmt aber keinen Schaden und bekommt keinen Hunger.
 * Nur im Speicher: nach einem Neustart oder Ausloggen ist er wieder aus.
 */
public final class TestMode implements Listener {

    private final JavaPlugin plugin;
    private final Set<UUID> testers = new HashSet<>();

    public TestMode(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isTester(Player p) {
        return p != null && this.testers.contains(p.getUniqueId());
    }

    /** Umschalten, gibt den neuen Zustand zurueck. */
    public boolean toggle(Player p) {
        set(p, !isTester(p));
        return isTester(p);
    }

    public void set(Player p, boolean on) {
        if (on) {
            this.testers.add(p.getUniqueId());
            p.setHealth(Math.max(p.getHealth(), 1));
            p.setFoodLevel(20);
            p.sendActionBar(Component.text("Testmodus an: kein Schaden", NamedTextColor.GOLD));
        } else {
            this.testers.remove(p.getUniqueId());
            p.sendActionBar(Component.text("Testmodus aus", NamedTextColor.GRAY));
        }
    }

    /** Ganz zuletzt: Schaden fuer Tester abfangen. /kill und das Nichts wirken weiter. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || !isTester(p)) return;
        EntityDamageEvent.DamageCause c = event.getCause();
        if (c == EntityDamageEvent.DamageCause.KILL || c == EntityDamageEvent.DamageCause.VOID) return;
        double dmg = event.getFinalDamage();
        event.setCancelled(true);
        p.setFireTicks(0);
        if (dmg > 0.05) {
            p.playHurtAnimation(0);
            p.sendActionBar(Component.text(String.format(java.util.Locale.ROOT, "Testmodus: %.1f Schaden abgefangen (%s)", dmg,
                    c.name().toLowerCase(java.util.Locale.ROOT)), NamedTextColor.GOLD));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player p && isTester(p) && event.getFoodLevel() < p.getFoodLevel()) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.testers.remove(event.getPlayer().getUniqueId());
    }
}
