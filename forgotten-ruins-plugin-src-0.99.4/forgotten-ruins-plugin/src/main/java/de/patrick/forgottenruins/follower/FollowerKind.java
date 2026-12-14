package de.patrick.forgottenruins.follower;

import de.patrick.forgottenruins.statue.StatueKind;

import java.util.Locale;

/** TP1 (0.76): die beiden Anhaenger und ihre Buchstaende. */
public enum FollowerKind {
    /** Engel-Seite: Dorfbewohner-Gestalt, weisse Robe mit rotem Kreuz. Arbeitsplatz: Engelsstand. */
    KREUZRITTER(StatueKind.ENGEL, "Kreuzritter", "engel", "Engelsstand"),
    /** Teufel-Seite: Illager-Gestalt, schwarz-rote Robe, Kapuze. Arbeitsplatz: Teufelsstand. */
    SATANIST(StatueKind.TEUFEL, "Satanist", "teufel", "Teufelsstand");

    public final StatueKind side;
    public final String displayName;
    public final String standId;
    public final String standName;

    FollowerKind(StatueKind side, String displayName, String standId, String standName) {
        this.side = side;
        this.displayName = displayName;
        this.standId = standId;
        this.standName = standName;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Schluessel in balance.yml (anhaenger.kreuzritter / anhaenger.satanist). */
    public String path() {
        return "anhaenger." + id() + ".";
    }

    public static FollowerKind byId(String id) {
        if (id == null) return null;
        for (FollowerKind k : values()) if (k.id().equalsIgnoreCase(id) || k.standId.equalsIgnoreCase(id)) return k;
        return null;
    }

    public static FollowerKind of(StatueKind side) {
        return side == StatueKind.ENGEL ? KREUZRITTER : SATANIST;
    }
}
