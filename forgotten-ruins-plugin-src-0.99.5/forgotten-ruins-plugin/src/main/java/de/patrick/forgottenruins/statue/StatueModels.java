package de.patrick.forgottenruins.statue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Liest statues.json (erzeugt von tools/gen_pack.py): fuer jede Figur und Variante die Koerperteile
 * und pro Pose eine Matrix je Teil. Die Matrix bildet den Item-Modellraum auf die Welt ab
 * (Fuesse = Ursprung, Gierwinkel 0); das Plugin setzt nur noch die Drehung um die Hochachse davor.
 */
public final class StatueModels {

    public static final int POSE_COUNT = 4;

    /** Fassung einer Statue: normal, verwahrlost, oder makellos fuer die Kathedralen (Phase 6.2). */
    public enum Finish {
        NORMAL, WEATHERED, HEAVEN, HELL,
        /** TP14 (0.70): Behemoths Lavarisse je HP-Stufe (1 = 75 % ... 4 = 10 %). */
        WOUND1, WOUND2, WOUND3, WOUND4;

        /** Fassung fuer Riss-Stufe 0..4 (0 = normal). */
        public static Finish wound(int stage) {
            return switch (stage) {
                case 1 -> WOUND1;
                case 2 -> WOUND2;
                case 3 -> WOUND3;
                case 4 -> WOUND4;
                default -> NORMAL;
            };
        }
    }

    /** woundModels: TP14, vier Riss-Stufen (fehlen sie, gilt das normale Modell). brokenOffModel: TP13, Michaels
     *  abgebrochener Fluegel (sonst null). */
    public record Part(String name, boolean broken, Key model, Key weatheredModel, Key heavenModel, Key hellModel,
                       List<Key> woundModels, Key brokenOffModel) {
        public Key model(Finish finish) {
            return switch (finish) {
                case WEATHERED -> this.weatheredModel;
                case HEAVEN -> this.heavenModel;
                case HELL -> this.hellModel;
                case WOUND1 -> this.woundModels.get(0);
                case WOUND2 -> this.woundModels.get(1);
                case WOUND3 -> this.woundModels.get(2);
                case WOUND4 -> this.woundModels.get(3);
                default -> this.model;
            };
        }
    }

    /**
     * eyesModel/eyePoses: leuchtende Augen (Wut), koennen fehlen.
     * livingPoses/eyeLivingPoses (Phase 6.3): Haltungen der Diener, siehe {@link #LIVING_POSE_COUNT}. Leer bei Figuren ohne Diener.
     */
    public record Variant(List<Part> parts, List<Matrix4f[]> poses, Key eyesModel, List<Matrix4f> eyePoses,
                          List<Matrix4f[]> livingPoses, List<Matrix4f> eyeLivingPoses) {
        public boolean hasLivingPoses() {
            return this.livingPoses.size() >= LIVING_POSE_COUNT;
        }

        /** Haltung fuer einen Diener; fehlt eine Sonderhaltung (alte Figuren), gilt Zuschlagen bzw. Ausholen. */
        public int livingPose(int pose) {
            if (pose < this.livingPoses.size()) return pose;
            return pose == LIVING_SPECIAL_B ? LIVING_WINDUP : LIVING_STRIKE;
        }
    }

    /** Lebendige Haltungen der Diener (gen_pack.py LIVING_POSE_NAMES): bereit, Schritt A, Schritt B, Ausholen, Zuschlagen. */
    public static final int LIVING_IDLE = 0, LIVING_STEP_A = 1, LIVING_STEP_B = 2, LIVING_WINDUP = 3, LIVING_STRIKE = 4;
    public static final int LIVING_POSE_COUNT = 5;
    /** Paket G: Sonderhaltungen der eigenen Diener-Figuren (gen_servants.py), je Variante mit eigener Bedeutung. */
    public static final int LIVING_SPECIAL_A = 5, LIVING_SPECIAL_B = 6;

    private final Map<StatueKind, List<Variant>> variants = new EnumMap<>(StatueKind.class);
    /** Kleine Statuen (Phase 4): eigene Figuren, Schluessel "klein_engel" / "klein_teufel" in statues.json. */
    private final Map<StatueKind, List<Variant>> smallVariants = new EnumMap<>(StatueKind.class);
    /** Eigene Figuren der Bosse (Phase 6.6: "satan"), je eine Variante. */
    private final Map<String, Variant> bosses = new java.util.HashMap<>();
    /** MB3 (0.27): Michael als aufstellbare Statue (Trophaee Engel v10), Haltungen: wacht, bereit, erwachen, aufladen. */
    private Variant michaelStatue;
    /** MB5 (0.40): Behemoth als aufstellbare Statue (Trophaee Teufel v10), Haltungen: wacht, bereit, erwachen, feuer. */
    private Variant behemothStatue;
    /** 0.25.1: Skelette der Boss-Figuren (Ueberblendung im Plugin), fehlt bei Figuren ohne {@code rig}. */
    private final Map<String, Rig> rigs = new java.util.HashMap<>();
    /** Paket G (D9): eigene Figuren der Diener ("diener_engel" / "diener_teufel"); fehlen sie, nehmen Diener die Statuen. */
    private final Map<StatueKind, List<Variant>> servantVariants = new EnumMap<>(StatueKind.class);
    /** 0.29.2: Skelette der Diener (je Variante, Eintrag null ohne {@code rig}). */
    private final Map<StatueKind, List<Rig>> servantRigs = new EnumMap<>(StatueKind.class);

    public static StatueModels load(InputStream in) throws IOException {
        if (in == null) throw new IOException("statues.json fehlt im Plugin-Jar");
        StatueModels models = new StatueModels();
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (StatueKind kind : StatueKind.values()) {
                models.variants.put(kind, readVariants(root.getAsJsonArray(kind.id())));
                JsonArray small = root.getAsJsonArray("klein_" + kind.id());
                models.smallVariants.put(kind, small != null ? readVariants(small) : models.variants.get(kind));
                JsonArray servant = root.getAsJsonArray("diener_" + kind.id());
                models.servantVariants.put(kind, servant != null && !servant.isEmpty() ? readVariants(servant) : models.variants.get(kind));
                List<Rig> rigList = new ArrayList<>();
                if (servant != null) {
                    for (JsonElement se : servant) {
                        JsonObject so = se.getAsJsonObject();
                        rigList.add(so.has("rig") ? Rig.read(so.getAsJsonObject("rig")) : null);
                    }
                }
                models.servantRigs.put(kind, rigList);
            }
            for (String id : List.of("satan", "michael", "behemoth", "ophaniel_mensch", "ophaniel_loewe")) {   // 0.62: Ophaniels Gestalten     // 0.25: Michael (MB2), 0.38: Behemoth (MB5)
                JsonArray a = root.getAsJsonArray(id);
                if (a != null && !a.isEmpty()) {
                    models.bosses.put(id, readVariants(a).getFirst());
                    JsonObject first = a.get(0).getAsJsonObject();
                    if (first.has("rig")) models.rigs.put(id, Rig.read(first.getAsJsonObject("rig")));   // 0.25.1
                }
            }
            Variant m = models.bosses.get("michael");
            if (m != null && m.livingPoses().size() >= 10) {
                List<Matrix4f[]> lp = m.livingPoses();
                // 0.94: mit Augen (leuchten bei Trophaeen im Dunkeln), gleiche Haltungen wie der Koerper
                List<Matrix4f> el = m.eyeLivingPoses();
                boolean eyes = m.eyesModel() != null && el.size() >= 10;
                models.michaelStatue = new Variant(m.parts(), List.of(lp.get(9), lp.get(0), lp.get(8), lp.get(6)),
                        eyes ? m.eyesModel() : null, eyes ? List.of(el.get(9), el.get(0), el.get(8), el.get(6)) : List.of(),
                        List.of(), List.of());
            }
            Variant bh = models.bosses.get("behemoth");
            if (bh != null && bh.livingPoses().size() >= 11) {
                List<Matrix4f[]> lp = bh.livingPoses();
                List<Matrix4f> el = bh.eyeLivingPoses();
                boolean eyes = bh.eyesModel() != null && el.size() >= 11;
                models.behemothStatue = new Variant(bh.parts(), List.of(lp.get(10), lp.get(0), lp.get(9), lp.get(6)),
                        eyes ? bh.eyesModel() : null, eyes ? List.of(el.get(10), el.get(0), el.get(9), el.get(6)) : List.of(),
                        List.of(), List.of());
            }
        }
        return models;
    }

    /** TP14: wunde1_model ... wunde4_model, sonst das normale Modell. */
    private static List<Key> woundModels(JsonObject p, Key model) {
        List<Key> list = new ArrayList<>(4);
        for (int i = 1; i <= 4; i++) {
            String k = "wunde" + i + "_model";
            list.add(p.has(k) ? Key.key(p.get(k).getAsString()) : model);
        }
        return List.copyOf(list);
    }

    private static List<Variant> readVariants(JsonArray array) {
                List<Variant> list = new ArrayList<>();
                for (JsonElement ve : array) {
                    JsonObject v = ve.getAsJsonObject();
                    List<Part> parts = new ArrayList<>();
                    for (JsonElement pe : v.getAsJsonArray("parts")) {
                        JsonObject p = pe.getAsJsonObject();
                        Key model = Key.key(p.get("model").getAsString());
                        parts.add(new Part(p.get("name").getAsString(), p.get("broken").getAsBoolean(),
                                model, Key.key(p.get("weathered_model").getAsString()),
                                p.has("heaven_model") ? Key.key(p.get("heaven_model").getAsString()) : model,
                                p.has("hell_model") ? Key.key(p.get("hell_model").getAsString()) : model,
                                woundModels(p, model),
                                p.has("broken_off_model") ? Key.key(p.get("broken_off_model").getAsString()) : null));
                    }
                    List<Matrix4f[]> poses = readPoses(v.getAsJsonArray("poses"));
                    List<Matrix4f[]> living = v.has("living_poses") ? readPoses(v.getAsJsonArray("living_poses")) : List.of();
                    Key eyes = null;
                    List<Matrix4f> eyePoses = List.of();
                    List<Matrix4f> eyeLiving = List.of();
                    if (v.has("eyes")) {
                        JsonObject e = v.getAsJsonObject("eyes");
                        eyes = Key.key(e.get("model").getAsString());
                        List<Matrix4f> ep = new ArrayList<>();
                        for (JsonElement m : e.getAsJsonArray("poses")) ep.add(matrix(m.getAsJsonArray()));
                        eyePoses = List.copyOf(ep);
                        if (e.has("living_poses")) {
                            List<Matrix4f> el = new ArrayList<>();
                            for (JsonElement m : e.getAsJsonArray("living_poses")) el.add(matrix(m.getAsJsonArray()));
                            eyeLiving = List.copyOf(el);
                        }
                    }
                    list.add(new Variant(List.copyOf(parts), poses, eyes, eyePoses, living, eyeLiving));
                }
                return List.copyOf(list);
    }

    private static List<Matrix4f[]> readPoses(JsonArray array) {
        List<Matrix4f[]> poses = new ArrayList<>();
        for (JsonElement pose : array) {
            JsonArray mats = pose.getAsJsonArray();
            Matrix4f[] arr = new Matrix4f[mats.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = matrix(mats.get(i).getAsJsonArray());
            poses.add(arr);
        }
        return List.copyOf(poses);
    }

    private static Matrix4f matrix(JsonArray m) {
        float[] f = new float[16];
        for (int j = 0; j < 16; j++) f[j] = m.get(j).getAsFloat();
        return new Matrix4f().set(f);       // spaltenweise
    }

    /** Der Item-Display-Renderer dreht jedes Item um 180 Grad um die Hochachse; das wird hier zurueckgedreht. */
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);

    /**
     * Matrix eines Koerperteils fuer ein Item-Display, das an den Fuessen der Figur steht (Gierwinkel des Displays 0).
     * Gleiche Rechnung wie bei den jagenden Statuen, hier fuer Deko-Statuen.
     */
    public static Matrix4f partMatrix(Matrix4f poseMatrix, float yaw, boolean itemFlip) {
        Matrix4f m = new Matrix4f().rotateY((float) Math.toRadians(180.0 - yaw)).mul(poseMatrix);
        if (itemFlip) m.mul(ITEM_FLIP);
        return m;
    }

    /** Skelett einer Boss-Figur, null wenn statues.json keins enthaelt. */
    public Rig rig(String id) {
        return this.rigs.get(id);
    }

    /** Figur eines Bosses, null wenn statues.json sie nicht enthaelt. */
    public Variant boss(String id) {
        return this.bosses.get(id);
    }

    /** Gibt es die Statue des Mini-Bosses dieser Seite als Trophaee? */
    public boolean hasMiniBossStatue(StatueKind kind) {
        return kind == StatueKind.ENGEL ? this.michaelStatue != null : this.behemothStatue != null;
    }

    public Variant variant(StatueKind kind, int variant) {
        if (variant == Figures.MINI_BOSS && hasMiniBossStatue(kind)) return kind == StatueKind.ENGEL ? this.michaelStatue : this.behemothStatue;
        List<Variant> list = this.variants.get(kind);
        return list.get(Math.floorMod(variant, list.size()));
    }

    /** Figur eines Dieners (Paket G: eigene Modelle, getrennt von den Statuen). */
    public Variant servantVariant(StatueKind kind, int variant) {
        List<Variant> list = this.servantVariants.get(kind);
        return list.get(Math.floorMod(variant, list.size()));
    }

    /** 0.29.2: Skelett eines Dieners oder null. */
    public Rig servantRig(StatueKind kind, int variant) {
        List<Rig> list = this.servantRigs.get(kind);
        if (list == null || list.isEmpty()) return null;
        return list.get(Math.floorMod(variant, list.size()));
    }

    /** Phase 4: Zahl der Diener-Figuren (v0–v5). */
    public int servantVariantCount(StatueKind kind) {
        return this.servantVariants.get(kind).size();
    }

    public int variantCount(StatueKind kind) {
        return this.variants.get(kind).size();
    }

    public Variant variant(StatueKind kind, int variant, boolean small) {
        List<Variant> list = (small ? this.smallVariants : this.variants).get(kind);
        return list.get(Math.floorMod(variant, list.size()));
    }

    public int variantCount(StatueKind kind, boolean small) {
        return (small ? this.smallVariants : this.variants).get(kind).size();
    }
}
