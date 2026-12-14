package de.patrick.forgottenruins.reward;

import de.patrick.forgottenruins.dimension.DimensionKind;
import net.kyori.adventure.key.Key;

import java.util.Locale;

/**
 * Die Belohnungen der Bosse (Phase 6.7, Paket H). Jede gibt es pro Server genau einmal.
 * Ophaniel (Himmel): Statue, Schwingen, Auge. Satan (Hoelle): Statue, Schwert, Herz, Schaedel (BL6).
 */
public enum RewardType {
    OPHANIEL_STATUE("ophaniel_statue", DimensionKind.HEAVEN),
    WINGS("wings", DimensionKind.HEAVEN),
    EYE("eye", DimensionKind.HEAVEN),
    /** BL10: Ring des Ophaniel, in der zweiten Hand zu tragen. */
    RING("ring", DimensionKind.HEAVEN),
    SATAN_STATUE("satan_statue", DimensionKind.HELL),
    SWORD("sword", DimensionKind.HELL),
    HEART("heart", DimensionKind.HELL),
    /** BL6: Schaedel des Satans, auf dem Kopf zu tragen. */
    SKULL("skull", DimensionKind.HELL);

    private final String id;
    private final DimensionKind side;

    RewardType(String id, DimensionKind side) {
        this.id = id;
        this.side = side;
    }

    /** Kurzname fuer Befehle, Speicherdatei und Item-Daten. */
    public String id() { return this.id; }

    /** Dimension (und damit Boss), aus der die Belohnung stammt. */
    public DimensionKind side() { return this.side; }

    /** Item-Modell im Ressourcenpaket ({@code assets/forgotten_ruins/items/reward/<id>.json}). */
    public Key model() { return Key.key("forgotten_ruins", "reward/" + this.id); }

    public String nameKey() { return "item.forgotten_ruins.reward." + this.id; }

    /** Deutscher Name fuer Befehle und Meldungen auf der Konsole. */
    public String displayName() {
        return switch (this) {
            case OPHANIEL_STATUE -> "Statue des Ophaniel";
            case WINGS -> "Schwingen des Ophanim";
            case EYE -> "Auge des Ophanim";
            case RING -> "Ring des Ophaniel";
            case SATAN_STATUE -> "Statue des Satans";
            case SWORD -> "Keule des Satans";
            case HEART -> "Herz des Satans";
            case SKULL -> "Schädel des Satans";
        };
    }

    /** BL7/BL8: Skin, der am Amboss auf ein Item kommt (Schwingen auf Elytren, Schaedel auf Helme). */
    public boolean isSkin() {
        return this == WINGS || this == SKULL;
    }

    public boolean isStatue() {
        return this == OPHANIEL_STATUE || this == SATAN_STATUE;
    }

    public static RewardType byId(String id) {
        if (id == null) return null;
        String s = id.toLowerCase(Locale.ROOT);
        for (RewardType t : values()) if (t.id.equals(s)) return t;
        return null;
    }
}
