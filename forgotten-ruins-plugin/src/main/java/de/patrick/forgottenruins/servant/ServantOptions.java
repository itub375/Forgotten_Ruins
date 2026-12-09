package de.patrick.forgottenruins.servant;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueKind;

import java.util.List;

/**
 * Einstellungen eines Dieners. Normale Diener nehmen die Werte aus {@code servants} in der config.yml.
 * Der Platzhalter-Boss aus Phase 6.4 ist ein grosser "Diener" mit mehreren Faehigkeiten und eigener Angriffspause.
 *
 * @param scale            Groesse der Figur (1 = mittlere Statue)
 * @param health           Leben
 * @param followRange      so weit sucht und verfolgt er Spieler
 * @param abilities        Faehigkeiten; die erste bestimmt die Bewegung (Abstand halten, Anlauf nehmen ...)
 * @param attackPauseTicks feste Pause nach jedem Angriff (0 = Abklingzeit der jeweiligen Faehigkeit)
 * @param damageMultiplier Faktor auf allen Schaden, den er austeilt
 * @param radiusFactor     Faktor auf Druckwelle und Feuerkreis
 * @param experience       Erfahrung beim Tod durch einen Spieler
 * @param nameKey          Uebersetzungsschluessel des Namens (Todesmeldungen)
 * @param boss             Boss: kein Ausweichen auf feste Abklingzeiten, eigene Erfahrung, nicht in Wellen gezaehlt
 */
public record ServantOptions(double scale, double health, double followRange, List<Servant.Ability> abilities,
                             int attackPauseTicks, double damageMultiplier, double radiusFactor, int experience,
                             String nameKey, boolean boss) {

    public ServantOptions {
        abilities = List.copyOf(abilities);
        if (abilities.isEmpty()) throw new IllegalArgumentException("Diener ohne Faehigkeit");
    }

    /** Ein normaler Diener: eine Faehigkeit je Figur und Variante. */
    public static ServantOptions servant(Balance b, StatueKind kind, int variant) {
        return new ServantOptions(b.servantScale, figureValue(kind, variant, "health", b.servantHealth), b.servantFollowRange,
                Servant.Ability.all(kind, variant), 0, 1.0, 1.0, b.servantExperience,
                NAME_PREFIX + de.patrick.forgottenruins.statue.Figures.name(kind, variant), false);    // NA1
    }

    /** Phase 4: Wert je Figur aus balance.yml (servants.figures.engel.v4.health ...), sonst der Standard. */
    public static double figureValue(StatueKind kind, int variant, String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("servants.figures." + kind.id() + ".v" + variant + "." + key, def);
    }

    /** nameKey mit diesem Zeichen davor ist ein fester Name (NA1: „Uriel“), sonst ein Uebersetzungsschluessel. */
    public static final String NAME_PREFIX = "=";

    /** Name fuer das Wesen (Todesmeldungen). */
    public net.kyori.adventure.text.Component name() {
        return this.nameKey.startsWith(NAME_PREFIX) ? net.kyori.adventure.text.Component.text(this.nameKey.substring(NAME_PREFIX.length()))
                : net.kyori.adventure.text.Component.translatable(this.nameKey);
    }

    /** 0.59.1: andere Reichweite (Balkon-Test: Engel sollen die ganze Kathedrale abdecken). */
    public ServantOptions withFollowRange(double range) {
        return new ServantOptions(this.scale, this.health, range, this.abilities, this.attackPauseTicks, this.damageMultiplier,
                this.radiusFactor, this.experience, this.nameKey, this.boss);
    }

    public ServantOptions withAbilities(List<Servant.Ability> list, int pauseTicks) {
        return new ServantOptions(this.scale, this.health, this.followRange, list, pauseTicks, this.damageMultiplier,
                this.radiusFactor, this.experience, this.nameKey, this.boss);
    }
}
