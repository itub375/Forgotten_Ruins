package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.StatueModels;

import java.util.List;

/**
 * Behemoth, der Teufelsdrache (MB5, Phase 5 Schritt 5): Mini-Boss im Nether-Kloster.
 * <p>
 * Schritt 1 (0.38): Aussehen. Die Figur ist ein Satz Item-Displays mit Skelett wie bei Michael; dafuer wird
 * {@link MichaelFigure} wiederverwendet (sie haengt nur an Modell, Skelett und Haltungsnummer). Hier stehen die
 * Haltungen des Behemoth, Reihenfolge wie {@code gen_pack.BEHEMOTH_POSE_NAMES}.
 */
public final class BehemothFigure {

    public static final int POSE_IDLE = 0, POSE_STEP_A = 1, POSE_STEP_B = 2, POSE_WINDUP = 3, POSE_STRIKE = 4,
            POSE_INHALE = 5, POSE_FIRE = 6, POSE_CROUCH = 7, POSE_STOMP = 8, POSE_AWAKEN = 9, POSE_GUARD = 10,
            // TP10 (0.71): Tod
            POSE_DEATH_STAGGER = 11, POSE_SPIT_LEFT = 12, POSE_SPIT_RIGHT = 13, POSE_SPIT_UP = 14, POSE_SPIT_DOWN = 15,
            POSE_DEATH_REAR = 16, POSE_AXE_STUCK = 17;
    /** Wie gen_pack.BEHEMOTH_POSE_NAMES. */
    public static final List<String> POSE_NAMES = List.of("bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen",
            "luftholen", "feuer", "ducken", "stampfen", "erwachen", "wacht",
            "tod_taumeln", "tod_speien_links", "tod_speien_rechts", "tod_speien_oben", "tod_speien_unten", "tod_aufbaeumen", "tod_axt");

    private BehemothFigure() {
    }

    /** Figur aus statues.json, null wenn das Plugin-Jar sie nicht enthaelt. */
    public static StatueModels.Variant model(StatueModels models) {
        StatueModels.Variant v = models.boss("behemoth");
        return v != null && v.livingPoses().size() >= POSE_NAMES.size() ? v : null;
    }

    /** Neue Figur in der normalen Fassung (Schwarzstein mit Glutadern), null ohne Modell. */
    public static MichaelFigure create(StatueModels models, double scale) {
        StatueModels.Variant v = model(models);
        if (v == null) return null;
        return new MichaelFigure(v, models.rig("behemoth"), StatueModels.Finish.NORMAL, scale);
    }

    public static int poseByName(String name) {
        return POSE_NAMES.indexOf(name);
    }
}
