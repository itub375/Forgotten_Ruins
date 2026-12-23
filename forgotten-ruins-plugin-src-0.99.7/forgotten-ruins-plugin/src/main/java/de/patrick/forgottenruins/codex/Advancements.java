package de.patrick.forgottenruins.codex;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;

/**
 * Fortschritte (Erfolge) aus dem mitgebrachten Datapack ({@code data/forgotten_ruins/advancement/...}) vergeben und
 * abfragen. Alle haben das Kriterium {@code minecraft:impossible}; das Plugin vergibt sie selbst.
 */
public final class Advancements {

    private Advancements() {}

    private static Advancement get(String path) {
        return Bukkit.getAdvancement(new NamespacedKey("forgotten_ruins", path));
    }

    /** Vergeben. True, wenn er neu ist (Meldung und Toast kommen vom Spiel). */
    public static boolean grant(Player p, String path) {
        Advancement a = get(path);
        if (a == null) return false;
        AdvancementProgress progress = p.getAdvancementProgress(a);
        if (progress.isDone()) return false;
        for (String c : progress.getRemainingCriteria()) progress.awardCriteria(c);
        return true;
    }

    public static boolean has(Player p, String path) {
        Advancement a = get(path);
        return a != null && p.getAdvancementProgress(a).isDone();
    }

    /** Zuruecknehmen (nur fuer Testbefehle). */
    public static void revoke(Player p, String path) {
        Advancement a = get(path);
        if (a == null) return;
        AdvancementProgress progress = p.getAdvancementProgress(a);
        for (String c : progress.getAwardedCriteria()) progress.revokeCriteria(c);
    }

    public static boolean exists(String path) {
        return get(path) != null;
    }
}
