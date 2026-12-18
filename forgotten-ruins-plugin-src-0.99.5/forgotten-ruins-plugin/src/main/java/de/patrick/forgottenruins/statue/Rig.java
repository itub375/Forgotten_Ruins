package de.patrick.forgottenruins.statue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Skelett einer Figur (0.25.1, {@code rig} in statues.json, erzeugt von tools/gen_pack.py).
 * <p>
 * Je Haltung und Teil eine Drehung und Verschiebung <i>relativ zum Elternteil</i>. Damit rechnet das Plugin
 * Zwischenhaltungen selbst: jedes Gelenk dreht fuer sich (Slerp), die Kette wird neu verknuepft. Gehaltenes
 * (Schwert, Schild) bleibt so fest an der Hand, statt sich wie bei der Ueberblendung des Clients zu loesen.
 * <p>
 * Weltmatrix eines Teils: {@code prefix * G * suffix}, mit {@code G = G(eltern) * lokal}.
 */
public final class Rig {

    public final int[] parents;
    public final Matrix4f prefix;
    public final Matrix4f[] suffix;
    /** [Haltung][Teil] */
    public final Quaternionf[][] rotations;
    public final Vector3f[][] offsets;
    /** Teil, an dem die Augen haengen (-1: keine), und ihr eigener Nachsatz. */
    public final int eyePart;
    public final Matrix4f eyeSuffix;

    private Rig(int[] parents, Matrix4f prefix, Matrix4f[] suffix, Quaternionf[][] rotations, Vector3f[][] offsets,
                int eyePart, Matrix4f eyeSuffix) {
        this.parents = parents;
        this.prefix = prefix;
        this.suffix = suffix;
        this.rotations = rotations;
        this.offsets = offsets;
        this.eyePart = eyePart;
        this.eyeSuffix = eyeSuffix;
    }

    public int poseCount() {
        return this.rotations.length;
    }

    public int partCount() {
        return this.parents.length;
    }

    static Rig read(JsonObject o) {
        JsonArray par = o.getAsJsonArray("parents");
        int[] parents = new int[par.size()];
        for (int i = 0; i < parents.length; i++) parents[i] = par.get(i).getAsInt();
        Matrix4f prefix = matrix(o.getAsJsonArray("prefix"));
        JsonArray suf = o.getAsJsonArray("suffix");
        Matrix4f[] suffix = new Matrix4f[suf.size()];
        for (int i = 0; i < suffix.length; i++) suffix[i] = matrix(suf.get(i).getAsJsonArray());
        List<Quaternionf[]> rots = new ArrayList<>();
        List<Vector3f[]> offs = new ArrayList<>();
        for (JsonElement pe : o.getAsJsonArray("poses")) {
            JsonArray locs = pe.getAsJsonArray();
            Quaternionf[] q = new Quaternionf[locs.size()];
            Vector3f[] t = new Vector3f[locs.size()];
            for (int i = 0; i < q.length; i++) {
                JsonObject l = locs.get(i).getAsJsonObject();
                JsonArray qa = l.getAsJsonArray("q"), ta = l.getAsJsonArray("t");
                q[i] = new Quaternionf(qa.get(0).getAsFloat(), qa.get(1).getAsFloat(), qa.get(2).getAsFloat(), qa.get(3).getAsFloat()).normalize();
                t[i] = new Vector3f(ta.get(0).getAsFloat(), ta.get(1).getAsFloat(), ta.get(2).getAsFloat());
            }
            rots.add(q);
            offs.add(t);
        }
        int eyePart = o.has("eye_part") ? o.get("eye_part").getAsInt() : -1;
        Matrix4f eyeSuffix = o.has("eye_suffix") ? matrix(o.getAsJsonArray("eye_suffix")) : null;
        return new Rig(parents, prefix, suffix, rots.toArray(new Quaternionf[0][]), offs.toArray(new Vector3f[0][]), eyePart, eyeSuffix);
    }

    private static Matrix4f matrix(JsonArray m) {
        float[] f = new float[16];
        for (int i = 0; i < 16; i++) f[i] = m.get(i).getAsFloat();
        return new Matrix4f().set(f);
    }
}
