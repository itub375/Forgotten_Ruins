package de.patrick.forgottenruins.statue;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.site.Realm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * Roadmap Phase 1: welche Figur an welchem Ort steht.
 * <ul>
 *   <li><b>GR1</b> Sechs Varianten je Figur (v0–v5). Je Ort steht in {@code sites.figures.<ort>}, welche erscheinen
 *       duerfen: alte Orte v0–v2, das Kloster (Phase 3) v3–v5. Varianten ohne Modell in statues.json werden
 *       uebersprungen; bleibt keine uebrig, gelten alle vorhandenen (bis Phase 2 also v0–v2).</li>
 *   <li><b>GR2</b> Welt-Regel {@code sites.world-rule}: in der Oberwelt nur Engel, im Nether nur Teufel. Gilt fuer alle
 *       Orte (Altar, Friedhof, Kirche samt kleinen Statuen), nicht fuer Himmel, Hoelle und Testbefehle.</li>
 *   <li><b>NA1</b> Namen der Figuren ({@code names.engel.v0} …), statt „v0“.</li>
 * </ul>
 */
public final class Figures {

    /** v0–v5. */
    public static final int MAX_VARIANTS = 6;
    /** MB3 (0.27): Statue des Mini-Bosses als Trophaee (Engel: Michael; spaeter Teufel: Behemoth). Keine Figur der Orte. */
    public static final int MINI_BOSS = 10;

    /** Schluessel der Orte unter {@code sites.figures}. */
    public static final String SHRINE = "shrine", GRAVEYARD = "graveyard", CHURCH = "church", MONASTERY = "monastery";

    private static final List<Integer> OLD_SITES = List.of(0, 1, 2);
    private static final List<Integer> NEW_SITES = List.of(3, 4, 5);

    /** NA1: Vorschlaege der Roadmap. Teufel v0 ist ein Platzhalter (Asmoday, mit Widderkopf), bitte bestaetigen. */
    private static final String[] ANGEL_NAMES = {"Uriel", "Azrael", "Jophiel", "Raphael", "Gabriel", "Camael"};
    private static final String[] DEVIL_NAMES = {"Asmoday", "Aym", "Amon", "Focalor", "Morax", "Malphas"};

    private static final Set<String> warned = new HashSet<>();
    private static Logger logger;

    private Figures() {}

    public static void setLogger(Logger l) {
        logger = l;
    }

    // =====================================================================
    // GR1: Varianten je Ort
    // =====================================================================

    /** Erlaubte Varianten eines Ortes laut balance.yml (ohne Ruecksicht auf vorhandene Modelle). */
    public static List<Integer> pool(String place) {
        List<Integer> def = MONASTERY.equals(place) ? NEW_SITES : OLD_SITES;
        List<?> raw = BalanceFile.root().getList("sites.figures." + place);
        if (raw == null || raw.isEmpty()) return def;
        List<Integer> out = new ArrayList<>();
        for (Object o : raw) {
            int v = parse(o);
            if (v >= 0 && v < MAX_VARIANTS && !out.contains(v)) out.add(v);
        }
        return out.isEmpty() ? def : List.copyOf(out);
    }

    /** Erlaubte Varianten, die es fuer diese Figur auch als Modell gibt. Nie leer. */
    public static List<Integer> available(String place, StatueKind kind, StatueModels models) {
        int count = models.variantCount(kind);
        List<Integer> out = new ArrayList<>();
        for (int v : pool(place)) if (v < count) out.add(v);
        if (out.isEmpty()) {
            if (warned.add(place + "/" + kind.id()) && logger != null) {
                logger.info("Figuren: " + place + " erlaubt " + pool(place) + ", für " + kind.id() + " gibt es aber nur Modelle v0–v"
                        + (count - 1) + ". Bis die Modelle da sind, erscheinen alle vorhandenen.");
            }
            for (int v = 0; v < count; v++) out.add(v);
        }
        return out;
    }

    /** Zufaellige Variante fuer einen Ort. */
    public static int pick(String place, StatueKind kind, StatueModels models) {
        List<Integer> list = available(place, kind, models);
        return list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    /** Gibt es ein Modell fuer diese Variante? (fuer Testbefehle) */
    public static boolean exists(StatueKind kind, int variant, StatueModels models) {
        if (variant == MINI_BOSS) return models.hasMiniBossStatue(kind);
        return variant >= 0 && variant < models.variantCount(kind);
    }

    private static int parse(Object o) {
        if (o instanceof Number n) return n.intValue();
        String s = String.valueOf(o).trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("v")) s = s.substring(1);
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // =====================================================================
    // GR2: Oberwelt nur Engel, Nether nur Teufel
    // =====================================================================

    public static boolean worldRule() {
        return BalanceFile.b("sites.world-rule", true);
    }

    /** Figur, die in dieser Welt erscheinen darf. Ausserhalb von Oberwelt und Nether bleibt es bei {@code wanted}. */
    public static StatueKind forRealm(Realm realm, StatueKind wanted) {
        if (!worldRule() || wanted == null) return wanted;
        return switch (realm) {
            case OVERWORLD -> StatueKind.ENGEL;
            case NETHER -> StatueKind.TEUFEL;
            default -> wanted;
        };
    }

    /** Neue Figur fuer einen Ort mit einer einzelnen Statue (Altar, Friedhof): nach Welt-Regel, sonst zufaellig. */
    public static StatueKind randomFor(Realm realm) {
        StatueKind any = ThreadLocalRandom.current().nextBoolean() ? StatueKind.ENGEL : StatueKind.TEUFEL;
        return forRealm(realm, any);
    }

    // =====================================================================
    // NA1: Namen
    // =====================================================================

    /** Name einer Figur, z. B. „Uriel“. Unbekannte Variante: „Engel v7“. */
    public static String name(StatueKind kind, int variant) {
        String[] defaults = kind == StatueKind.ENGEL ? ANGEL_NAMES : DEVIL_NAMES;
        String def = variant == MINI_BOSS ? (kind == StatueKind.ENGEL ? "Michael" : "Behemoth")
                : variant >= 0 && variant < defaults.length ? defaults[variant]
                : (kind == StatueKind.ENGEL ? "Engel" : "Teufel") + " v" + variant;
        String s = BalanceFile.root().getString("names." + kind.id() + ".v" + variant, def);
        return s == null || s.isBlank() ? def : s.trim();
    }

    /** Fuer Meldungen: „Uriel (Engel v0)“. */
    public static String label(StatueKind kind, int variant) {
        return name(kind, variant) + " (" + (kind == StatueKind.ENGEL ? "Engel" : "Teufel") + " v" + variant + ")";
    }
}
