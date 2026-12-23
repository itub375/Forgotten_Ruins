package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.StatueModels;

import java.util.List;

/**
 * Satan, Herrscher der Unterwelt (SH11, 0.51): neue Figur als Riese (Scheitel 7,5 Bloecke bei Groesse 1).
 * <p>
 * Ein Satz Item-Displays mit Skelett wie bei Michael und Behemoth; die Anzeige uebernimmt {@link MichaelFigure}.
 * Hier stehen die Haltungen, Reihenfolge wie {@code gen_pack.SATAN_POSE_NAMES}. Die Keule ist immer in der rechten
 * Hand (beim Sitzen lehnt sie rechts am Thron). Das Teil "tnt" ist nur beim Wurf zu sehen ({@link #TNT_POSES}).
 */
public final class SatanFigure {

    /** Wie gen_pack.SATAN_POSE_NAMES. */
    public static final List<String> POSE_NAMES = List.of("bereit", "schritt_a", "schritt_b",
            "sitzen", "sitzen_zucken", "greifen", "anschauen", "wurf_ausholen", "wurf",
            "aufstehen", "absprung", "sprung", "landung",
            "oben_ausholen", "oben_schlag",
            "seite_ausholen", "seite_mitte", "seite_schlag",
            "flug_auf", "flug_ab", "fallen", "hocke",
            "feuerstrahl", "beschwoerung", "saugen", "stampfer_heben", "stampfer", "heilen",
            "statue_schrei", "statue_flug", "statue_stampf",                  // Statue des Satans (24.11.2026)
            "tod_taumeln", "tod_knie", "tod_aufbaeumen",
            "tod_knie2", "tod_vier", "tod_vier2", "tod_aufbaeumen2",
            "oben_vorn", "seite_vorn",                                    // 0.79: Arm vorn herum zum Ausholen
            "horn_bruellen", "horn_knie", "horn_knie2",                   // 0.79: Horn bricht ab
            "arm_halten", "arm_halten2", "keule_heben");             // 0.68.2                     // TP8 (0.68): Satans Tod

    /** In diesen Haltungen liegt der TNT-Block in der rechten Hand. */
    public static final List<String> TNT_POSES = List.of("greifen", "anschauen", "wurf_ausholen", "wurf");

    public static final String TNT_PART = "tnt";

    private SatanFigure() {
    }

    /** Figur aus statues.json, null wenn das Plugin-Jar sie nicht enthaelt (oder noch die alte Figur). */
    public static StatueModels.Variant model(StatueModels models) {
        StatueModels.Variant v = models.boss("satan");
        return v != null && v.livingPoses().size() >= POSE_NAMES.size() ? v : null;
    }

    /** Neue Figur, null ohne Modell. Das TNT ist zunaechst ausgeblendet. */
    public static MichaelFigure create(StatueModels models, double scale) {
        StatueModels.Variant v = model(models);
        if (v == null) return null;
        return new MichaelFigure(v, models.rig("satan"), StatueModels.Finish.NORMAL, scale);
    }

    public static int pose(String name) {
        return POSE_NAMES.indexOf(name);
    }

    /** SH16 (0.53): Vorschau der gluehenden Fassungen in Test und Vorfuehrung (Beschwoerung, Lava-Heilung). */
    public static void previewGlow(MichaelFigure f, int pose) {
        String n = pose >= 0 && pose < POSE_NAMES.size() ? POSE_NAMES.get(pose) : "";
        StatueModels.Finish fin = n.equals("beschwoerung") ? StatueModels.Finish.HEAVEN
                : n.equals("heilen") ? StatueModels.Finish.HELL : StatueModels.Finish.NORMAL;
        f.finish(fin);
        f.fullbright(fin != StatueModels.Finish.NORMAL);
    }

    public static boolean holdsTnt(int pose) {
        return pose >= 0 && pose < POSE_NAMES.size() && TNT_POSES.contains(POSE_NAMES.get(pose));
    }
}
