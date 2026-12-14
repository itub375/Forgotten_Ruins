package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.statue.Figures;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Kapitel und Eintraege des Codex (CO4, festgelegt 01.11.2026): 7 Kapitel, 55 Eintraege (0.48.6: Friedhoefe der Oberwelt).
 * <p>
 * Jeder Eintrag kennt sein Kapitel und seine Fundregel ({@link Gate}). Die Fundregeln wirken ab Schritt 2, wenn
 * Seiten als Items in den Truhen liegen; jetzt dienen sie nur als Liste.
 */
public final class CodexPages {

    /** Wo und ab wann eine Seite auftauchen kann. */
    public enum Gate {
        /** Kapitel 1: in allen Strukturen, Oberwelt und Nether */
        EVERYWHERE,
        /** in Strukturen der Oberwelt */
        OVERWORLD,
        /** nur im Kloster (Oberwelt) */
        MONASTERY,
        /** nur in der Belohnungstruhe von Michael */
        MICHAEL_CHEST,
        /** in Strukturen der Oberwelt, aber erst nachdem Michael besiegt wurde */
        AFTER_MICHAEL,
        /** nur in der Belohnungstruhe von Ophaniel */
        OPHANIEL_CHEST,
        /** in Strukturen des Nether */
        NETHER,
        /** nur im Nether-Kloster */
        NETHER_MONASTERY,
        /** nur in der Belohnungstruhe von Behemoth */
        BEHEMOTH_CHEST,
        /** in Strukturen des Nether, aber erst nachdem Behemoth besiegt wurde */
        AFTER_BEHEMOTH,
        /** nur in der Belohnungstruhe von Satan */
        SATAN_CHEST
    }

    /** Ein Kapitel: Nummer 1–7, Titel erst sichtbar, wenn man mindestens einen Eintrag daraus hat. */
    public record Chapter(int number, String key) {
        public Component title() {
            return Component.translatable("codex.forgotten_ruins.chapter." + this.key);
        }
    }

    /**
     * Ein Eintrag. {@code title} liefert den Titel (bei Figuren den Namen aus {@code balance.yml}, bei Items den
     * Spielnamen), {@code textKey} den Text.
     */
    public record Page(String id, Chapter chapter, Gate gate, Supplier<Component> title, String textKey) {}

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter(1, "ruins"),
            new Chapter(2, "faith"),
            new Chapter(3, "gods_world"),
            new Chapter(4, "highest_guardian"),
            new Chapter(5, "devils_despair"),
            new Chapter(6, "sinners_world"),
            new Chapter(7, "evil_lord"));

    /** Ids der Figurenseiten nach Variante v0–v5 (die Namen selbst kommen aus balance.yml). */
    private static final String[] ANGELS = {"uriel", "azrael", "jophiel", "raphael", "gabriel", "camael"};
    private static final String[] DEVILS = {"asmoday", "aym", "amon", "focalor", "morax", "malphas"};

    private static final Map<String, Page> BY_ID = new LinkedHashMap<>();
    public static final List<Page> ALL;

    static {
        Chapter c1 = CHAPTERS.get(0), c2 = CHAPTERS.get(1), c3 = CHAPTERS.get(2), c4 = CHAPTERS.get(3),
                c5 = CHAPTERS.get(4), c6 = CHAPTERS.get(5), c7 = CHAPTERS.get(6);

        // 1 · Die Ruinen (überall)
        own("ruinen", c1, Gate.EVERYWHERE);
        own("karten", c1, Gate.EVERYWHERE);
        own("statuen", c1, Gate.EVERYWHERE);
        item("zerfallstrank", c1, Gate.EVERYWHERE, "item.forgotten_ruins.decay_potion");
        own("totems", c1, Gate.EVERYWHERE);
        item("heilige_glocke", c1, Gate.EVERYWHERE, "item.forgotten_ruins.holy_bell");

        // 2 · Glauben Gottes (Oberwelt)
        own("altaere_oberwelt", c2, Gate.OVERWORLD);
        own("friedhoefe_oberwelt", c2, Gate.OVERWORLD);          // 0.48.6: eigene Seite fuer die Friedhoefe
        own("kirchen_oberwelt", c2, Gate.OVERWORLD);
        own("kloster_oberwelt", c2, Gate.OVERWORLD);
        own("kleine_engel", c2, Gate.OVERWORLD);
        own("mittlere_engel", c2, Gate.OVERWORLD);
        own("totems_engel", c2, Gate.OVERWORLD);
        item("daemonenschlaechter", c2, Gate.OVERWORLD, "enchantment.forgotten_ruins.demon_slayer");
        item("schutz_gabriels", c2, Gate.OVERWORLD, "enchantment.forgotten_ruins.gabriels_protection");
        figure("michael", c2, Gate.MONASTERY, StatueKind.ENGEL, Figures.MINI_BOSS);
        item("engelsschwert", c2, Gate.MICHAEL_CHEST, "item.forgotten_ruins.angel_sword");

        // 3 · Gottes Welt (Oberwelt, nach Michael)
        own("himmel", c3, Gate.AFTER_MICHAEL);
        own("kathedrale_himmel", c3, Gate.AFTER_MICHAEL);
        own("engel", c3, Gate.AFTER_MICHAEL);
        for (int v = 0; v <= 5; v++) figure(ANGELS[v], c3, Gate.AFTER_MICHAEL, StatueKind.ENGEL, v);

        // 4 · Oberster Wächter
        own("ophaniel", c4, Gate.AFTER_MICHAEL);
        item("auge", c4, Gate.OPHANIEL_CHEST, "item.forgotten_ruins.reward.eye");
        item("ring", c4, Gate.OPHANIEL_CHEST, "item.forgotten_ruins.reward.ring");
        item("schwingen", c4, Gate.OPHANIEL_CHEST, "item.forgotten_ruins.reward.wings");
        item("statue_ophaniel", c4, Gate.OPHANIEL_CHEST, "item.forgotten_ruins.reward.ophaniel_statue");

        // 5 · Verzweiflung des Teufels (Nether)
        own("altaere_nether", c5, Gate.NETHER);
        own("kirchen_nether", c5, Gate.NETHER);
        own("kloster_nether", c5, Gate.NETHER);
        own("kleine_teufel", c5, Gate.NETHER);
        own("mittlere_teufel", c5, Gate.NETHER);
        own("totems_teufel", c5, Gate.NETHER);
        item("blutsauger", c5, Gate.NETHER, "enchantment.forgotten_ruins.bloodsucker");
        item("beelzebubs_fliegen", c5, Gate.NETHER, "enchantment.forgotten_ruins.beelzebubs_flies");
        figure("behemoth", c5, Gate.NETHER_MONASTERY, StatueKind.TEUFEL, Figures.MINI_BOSS);
        item("teufelsaxt", c5, Gate.BEHEMOTH_CHEST, "item.forgotten_ruins.devil_axe");

        // 6 · Welt der Sünder (Nether, nach Behemoth)
        own("hoelle", c6, Gate.AFTER_BEHEMOTH);
        own("kathedrale_hoelle", c6, Gate.AFTER_BEHEMOTH);
        own("teufel", c6, Gate.AFTER_BEHEMOTH);
        for (int v = 0; v <= 5; v++) figure(DEVILS[v], c6, Gate.AFTER_BEHEMOTH, StatueKind.TEUFEL, v);

        // 7 · Der böse Herr
        own("satan", c7, Gate.AFTER_BEHEMOTH);
        item("schaedel", c7, Gate.SATAN_CHEST, "item.forgotten_ruins.reward.skull");
        item("herz", c7, Gate.SATAN_CHEST, "item.forgotten_ruins.reward.heart");
        item("schwert_satan", c7, Gate.SATAN_CHEST, "item.forgotten_ruins.reward.sword");
        item("statue_satan", c7, Gate.SATAN_CHEST, "item.forgotten_ruins.reward.satan_statue");

        ALL = List.copyOf(BY_ID.values());
    }

    private CodexPages() {}

    // ----- Bauhilfen (laufen im statischen Block oben) -----

    private static void own(String id, Chapter c, Gate g) {
        add(new Page(id, c, g, () -> Component.translatable("codex.forgotten_ruins.page." + id + ".title"),
                "codex.forgotten_ruins.page." + id + ".text"));
    }

    /**
     * 0.97: Item-Seiten haben einen eigenen (lateinischen) Seitentitel {@code page.<id>.title}; der Spielname des
     * Items ({@code nameKey}) bleibt im Spiel unveraendert.
     */
    private static void item(String id, Chapter c, Gate g, String nameKey) {
        String titleKey = "codex.forgotten_ruins.page." + id + ".title";
        add(new Page(id, c, g, () -> Component.translatable(titleKey), "codex.forgotten_ruins.page." + id + ".text"));
    }

    private static void figure(String id, Chapter c, Gate g, StatueKind kind, int variant) {
        add(new Page(id, c, g, () -> Component.text(Figures.name(kind, variant)), "codex.forgotten_ruins.page." + id + ".text"));
    }

    private static void add(Page p) {
        if (BY_ID.put(p.id(), p) != null) throw new IllegalStateException("Codex-Seite doppelt: " + p.id());
    }

    // ----- Abfragen -----

    public static Page byId(String id) {
        return BY_ID.get(id);
    }

    public static int total() {
        return ALL.size();
    }

    public static List<Page> of(Chapter c) {
        List<Page> out = new ArrayList<>();
        for (Page p : ALL) if (p.chapter().number() == c.number()) out.add(p);
        return Collections.unmodifiableList(out);
    }
}
