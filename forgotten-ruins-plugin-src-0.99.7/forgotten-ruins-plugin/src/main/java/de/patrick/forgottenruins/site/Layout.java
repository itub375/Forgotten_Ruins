package de.patrick.forgottenruins.site;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Wichtige Punkte eines Bauplans in Bauplan-Koordinaten (erzeugt von tools/build_church.py bzw. build_shrine.py).
 * {@link Placement} rechnet sie in Weltkoordinaten um.
 */
public final class Layout {

    public record Vec(int x, int y, int z) {}

    public record Socket(Vec block, int fx, int fz, String kind) {}

    public record ChestSpot(Vec pos, String loot, int fx, int fz) {}

    public final int sizeX, sizeY, sizeZ;
    public final Vec heart;
    public final List<Socket> sockets = new ArrayList<>();
    /** 0.23.1: feste Figur je Sockel (Variante), -1 = wuerfeln. Gleiche Reihenfolge wie {@link #sockets}. */
    public final List<Integer> socketVariants = new ArrayList<>();
    public final List<Vec> candles = new ArrayList<>();
    /** Plaetze der kleinen Statuen (Block unter den Fuessen, Blickrichtung, Figur). */
    public final List<Socket> smalls = new ArrayList<>();
    public final List<ChestSpot> chests = new ArrayList<>();
    /** Seelenfackeln im Treppenhaus: werden beim Nachfuellen ersetzt, falls eine Statue sie heruntergeworfen hat. */
    public final List<ChestSpot> torches = new ArrayList<>();
    public final Vec bell;
    public final Vec plate;
    /** Friedhof: Block, der die Variante verraet. */
    public final Vec variantMarker;
    /** Kloster (KO3): Labyrinth-Raster, sonst null. */
    public final Maze maze;
    /** Kloster: Bereich „im Labyrinth“ (x0, x1, z0, z1, y0, y1 in Bauplan-Koordinaten), sonst null. */
    public final int[] trigger;
    /** Kloster (MB1): grosser Sockel des Mini-Bosses, sonst null. */
    public final Socket boss;
    /** 0.26 (MB1): Bosshalle mit Empore, Kampfzone ab der ersten Stufe der Freitreppe ({x0,x1,y0,y1,z0,z1}, null wenn keine). */
    public final int[] hall, arena;
    /** 0.48: Kloster-Innenhof ({x0,x1,y0,y1,z0,z1}): dort wachsen keine zusaetzlichen Baeume (null wenn keiner). */
    public final int[] courtyard;
    /** 0.26: Fallgitter vor der Empore (Bloecke, die sich beim Kampfbeginn schliessen). */
    public final List<Vec> gate = new ArrayList<>();
    /**
     * 0.55 (Festung): Ebenen als Zonen der Jagd ({y0, y1} der Fuesse, Bauplan), leer = keine. Eine Statue jagt nur, wer
     * auf ihrer Ebene ist (wie die Labyrinth-Ebenen im Kloster).
     */
    public final List<int[]> levels = new ArrayList<>();
    /** 0.55: Saeulen des Gelaendes (Bauplan x -> z-Bereiche), null = ganzer Kasten {@link #trigger}. */
    public final Mask areaMask;
    /** 0.55: Saeulen des Hofs (Bosskampf), null = ganzer Kasten {@link #hall}/{@link #arena}. */
    public final Mask hallMask;

    /** 0.55: Saeulen-Maske: je Bauplan-x eine Liste von z-Bereichen. */
    public static final class Mask {
        private final java.util.Map<Integer, List<int[]>> rows = new java.util.HashMap<>();
        Mask(JsonArray spans) {
            for (JsonElement e : spans) {
                JsonArray a = e.getAsJsonArray();
                this.rows.computeIfAbsent(a.get(0).getAsInt(), k -> new ArrayList<>()).add(new int[] {a.get(1).getAsInt(), a.get(2).getAsInt()});
            }
        }
        public boolean contains(int x, int z) {
            List<int[]> r = this.rows.get(x);
            if (r == null) return false;
            for (int[] s : r) if (z >= s[0] && z <= s[1]) return true;
            return false;
        }
    }

    /** 0.55: Ebene (0, 1, …) zu einer Bauplan-Hoehe der Fuesse, -1 = keine. */
    public int levelAt(double y) {
        for (int k = 0; k < this.levels.size(); k++) if (y >= this.levels.get(k)[0] && y < this.levels.get(k)[1] + 1) return k;
        return -1;
    }

    /** Kloster (0.23): ab dieser Bauplan-Hoehe (Fuesse) ist man „oben im Kloster“, sonst {@link Integer#MAX_VALUE}. */
    public final int upperY0;
    public final JsonObject raw;

    /**
     * Labyrinth-Raster einer Kellerebene: Ecke (x0, z0) ist eine Wandlinie, Zelle (i, j) belegt die Bloecke
     * x0 + pitch * i + 1 … x0 + pitch * (i + 1) - 1 (ebenso z). Je Ebene ein Boden (Block), darueber {@code height} Luft.
     */
    public record Maze(int x0, int z0, int cells, int pitch, int height, int[] floors, List<Opening> openings, String loot,
                       String[] baked, List<List<int[]>> rooms) {
        /** Kammern (2 x 2 Zellen, linke obere Zelle) einer Ebene; sie bleiben bei jedem Labyrinth gleich. */
        public List<int[]> roomsOf(int level) { return level < this.rooms.size() ? this.rooms.get(level) : List.of(); }
        /** Liegt Zelle (i, j) in einer Kammer dieser Ebene? */
        public boolean inRoom(int level, int i, int j) {
            for (int[] r : roomsOf(level)) if (i >= r[0] && i <= r[0] + 1 && j >= r[1] && j <= r[1] + 1) return true;
            return false;
        }
        /** 0.23: Labyrinth steckt fertig in der Vorlage (je Ebene die offenen Waende), das Plugin bricht nichts aus. */
        public boolean isBaked() { return this.baked != null; }
        public int cellX(int i) { return this.x0 + this.pitch * i + 1; }
        public int cellZ(int j) { return this.z0 + this.pitch * j + 1; }
        /** Ebene (0, 1, …) zu einer Bauplan-Hoehe der Fuesse, -1 = keine. */
        public int levelAt(double y) {
            for (int k = 0; k < this.floors.length; k++) if (y >= this.floors[k] + 1 && y < this.floors[k] + 1 + this.height) return k;
            return -1;
        }
        /** Eingang bzw. Ausgang einer Ebene ({@code role} "entry"/"exit"), null wenn nicht angegeben. */
        public Opening opening(int level, String role) {
            for (Opening o : this.openings) if (o.level() == level && o.role().equals(role)) return o;
            return null;
        }
    }

    public record Opening(int level, int i, int j, String side, String role) {}

    private Layout(JsonObject o) {
        this.raw = o;
        JsonArray size = o.getAsJsonArray("size");
        this.sizeX = size.get(0).getAsInt();
        this.sizeY = size.get(1).getAsInt();
        this.sizeZ = size.get(2).getAsInt();
        this.heart = vec(o.get("heart"));
        for (JsonElement e : o.getAsJsonArray("sockets")) {
            JsonObject s = e.getAsJsonObject();
            JsonArray f = s.getAsJsonArray("facing");
            this.sockets.add(new Socket(vec(s.get("block")), f.get(0).getAsInt(), f.get(1).getAsInt(),
                    s.has("kind") ? s.get("kind").getAsString() : null));
            this.socketVariants.add(s.has("variant") ? s.get("variant").getAsInt() : -1);
        }
        for (JsonElement e : o.getAsJsonArray("candles")) this.candles.add(vec(e));
        if (o.has("smalls")) {
            for (JsonElement e : o.getAsJsonArray("smalls")) {
                JsonObject s = e.getAsJsonObject();
                JsonArray f = s.getAsJsonArray("facing");
                this.smalls.add(new Socket(vec(s.get("block")), f.get(0).getAsInt(), f.get(1).getAsInt(), s.get("kind").getAsString()));
            }
        }
        for (JsonElement e : o.getAsJsonArray("chests")) {
            JsonObject c = e.getAsJsonObject();
            JsonArray f = c.getAsJsonArray("facing");
            this.chests.add(new ChestSpot(vec(c.get("pos")), c.get("loot").getAsString(), f.get(0).getAsInt(), f.get(1).getAsInt()));
        }
        if (o.has("torches")) {
            for (JsonElement e : o.getAsJsonArray("torches")) {
                JsonObject c = e.getAsJsonObject();
                JsonArray f = c.getAsJsonArray("facing");
                this.torches.add(new ChestSpot(vec(c.get("pos")), null, f.get(0).getAsInt(), f.get(1).getAsInt()));
            }
        }
        this.bell = o.has("bell") ? vec(o.get("bell")) : null;
        this.plate = o.has("plate") ? vec(o.get("plate")) : null;
        this.variantMarker = o.has("variant_marker") ? vec(o.get("variant_marker")) : null;
        if (o.has("maze")) {
            JsonObject m = o.getAsJsonObject("maze");
            JsonArray fl = m.getAsJsonArray("floors");
            int[] floors = new int[fl.size()];
            for (int k = 0; k < floors.length; k++) floors[k] = fl.get(k).getAsInt();
            List<Opening> ops = new ArrayList<>();
            if (m.has("openings")) {
                for (JsonElement e : m.getAsJsonArray("openings")) {
                    JsonObject op = e.getAsJsonObject();
                    JsonArray c = op.getAsJsonArray("cell");
                    ops.add(new Opening(op.get("level").getAsInt(), c.get(0).getAsInt(), c.get(1).getAsInt(),
                            op.get("side").getAsString(), op.get("role").getAsString()));
                }
            }
            String[] baked = null;
            if (m.has("baked")) {
                JsonArray b = m.getAsJsonArray("baked");
                baked = new String[b.size()];
                for (int k = 0; k < baked.length; k++) baked[k] = b.get(k).getAsString();
            }
            List<List<int[]>> rooms = new ArrayList<>();
            if (m.has("rooms")) {
                for (JsonElement lvl : m.getAsJsonArray("rooms")) {
                    List<int[]> rs = new ArrayList<>();
                    for (JsonElement r : lvl.getAsJsonArray()) rs.add(new int[] {r.getAsJsonArray().get(0).getAsInt(), r.getAsJsonArray().get(1).getAsInt()});
                    rooms.add(List.copyOf(rs));
                }
            }
            this.maze = new Maze(m.get("x0").getAsInt(), m.get("z0").getAsInt(), m.get("cells").getAsInt(), m.get("pitch").getAsInt(),
                    m.get("height").getAsInt(), floors, List.copyOf(ops), m.has("loot") ? m.get("loot").getAsString() : null, baked,
                    List.copyOf(rooms));
        } else {
            this.maze = null;
        }
        if (o.has("maze_area")) {                                     // eigener Name: "trigger" nutzt der Altar schon (Radius)
            JsonObject t = o.getAsJsonObject("maze_area");
            this.trigger = new int[] {t.get("x0").getAsInt(), t.get("x1").getAsInt(), t.get("z0").getAsInt(), t.get("z1").getAsInt(),
                    t.get("y0").getAsInt(), t.get("y1").getAsInt()};
        } else {
            this.trigger = null;
        }
        this.upperY0 = o.has("upper_area") ? o.getAsJsonObject("upper_area").get("y0").getAsInt() : Integer.MAX_VALUE;
        if (o.has("boss")) {
            JsonObject b = o.getAsJsonObject("boss");
            JsonArray f = b.getAsJsonArray("facing");
            this.boss = new Socket(vec(b.get("block")), f.get(0).getAsInt(), f.get(1).getAsInt(), "engel");
        } else {
            this.boss = null;
        }
        this.hall = box(o, "hall");
        this.arena = box(o, "arena");
        this.courtyard = box(o, "courtyard");
        if (o.has("gate")) for (JsonElement e : o.getAsJsonArray("gate")) this.gate.add(vec(e));
        if (o.has("levels")) {
            for (JsonElement e : o.getAsJsonArray("levels")) {
                JsonArray a = e.getAsJsonArray();
                this.levels.add(new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()});
            }
        }
        this.areaMask = o.has("area_mask") ? new Mask(o.getAsJsonArray("area_mask")) : null;
        this.hallMask = o.has("hall_mask") ? new Mask(o.getAsJsonArray("hall_mask")) : null;
    }

    public int intIn(String section, String key, int def) {
        JsonObject s = this.raw.getAsJsonObject(section);
        return s != null && s.has(key) ? s.get(key).getAsInt() : def;
    }

    private static int[] box(JsonObject o, String key) {
        if (!o.has(key)) return null;
        JsonObject b = o.getAsJsonObject(key);
        return new int[] {b.get("x0").getAsInt(), b.get("x1").getAsInt(), b.get("y0").getAsInt(), b.get("y1").getAsInt(),
                b.get("z0").getAsInt(), b.get("z1").getAsInt()};
    }

    private static Vec vec(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new Vec(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    public static Layout load(InputStream in) throws IOException {
        if (in == null) throw new IOException("Bauplan-Daten fehlen im Plugin-Jar");
        try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Layout(JsonParser.parseReader(r).getAsJsonObject());
        }
    }
}
