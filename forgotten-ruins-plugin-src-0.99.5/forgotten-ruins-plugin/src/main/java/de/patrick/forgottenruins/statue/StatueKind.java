package de.patrick.forgottenruins.statue;

import net.kyori.adventure.key.Key;

import java.util.Locale;

/** Die beiden Figuren. Der Name ist zugleich der Schluessel in statues.json und im Ressourcenpaket. */
public enum StatueKind {
    ENGEL("forgotten_ruins:statue_touch_engel"),
    TEUFEL("forgotten_ruins:statue_touch_teufel");

    private final Key damageType;

    StatueKind(String damageType) {
        this.damageType = Key.key(damageType);
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Schadensart aus dem mitgebrachten Datapack, sorgt fuer die eigene Todesmeldung. */
    public Key damageType() {
        return this.damageType;
    }

    public static StatueKind byId(String id) {
        return valueOf(id.toUpperCase(Locale.ROOT));
    }
}
