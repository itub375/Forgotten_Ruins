package de.patrick.forgottenruins.site;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roadmap NE1 (0.30): duesterer Materialsatz fuer Orte im Nether. Die Vorlagen bleiben dieselben wie in der Oberwelt;
 * beim Setzen wird jeder Block umgesetzt (Zustaende wie Richtung, Haelfte, Form bleiben erhalten).
 * <ul>
 *   <li><b>Mauerwerk:</b> Steinziegel → polierte Schwarzsteinziegel (rissig, wo sie bemoost oder rissig waren),
 *       Bruchstein → Schwarzstein (selten vergoldet), gemeisselt → gemeisselter polierter Schwarzstein,
 *       glatter Stein und Andesit → polierter Schwarzstein bzw. Basalt.</li>
 *   <li><b>Holz:</b> Karmesin, im Wirrwald Wirrholz (Stamm → Stiel, Holz → Hyphen).</li>
 *   <li><b>Licht:</b> Laternen, Fackeln und Lagerfeuer brennen mit Seelenfeuer.</li>
 *   <li><b>Bewuchs nach Biom:</b> Gras/Moos → Nyzel (Karmesin-/Wirrwald), Seelenerde (Seelensandtal) oder Netherrack;
 *       Gras und Farn → Wurzeln, Blumen → Pilze bzw. Wither-Rosen; Laub → Warzenblock; Ranken, Wasser, Schnee → weg.</li>
 * </ul>
 * Herz und Sockel-Markierungen bleiben unveraendert, daran erkennt das Plugin den Ort.
 */
public final class NetherPalette {

    /** Bewuchs je nach Nether-Biom an der Ortsmitte. */
    public enum Theme { CRIMSON, WARPED, SOUL, WASTES }

    private final Theme theme;
    private final Set<Material> keep;
    /** 0.34: auch von Generierungs-Threads benutzt (Bau je Chunk). */
    private final Map<String, String> cache = new java.util.concurrent.ConcurrentHashMap<>();

    public NetherPalette(Theme theme, Set<Material> keep) {
        this.theme = theme;
        this.keep = keep;
    }

    /** Thema aus dem Biom an dieser Stelle. */
    public static Theme themeAt(World w, int x, int y, int z) {
        return themeOf(w.getBiome(x, y, z));
    }

    /** 0.34: Thema zu einem Biom (aus dem Biom-Generator, ohne Chunk). */
    public static Theme themeOf(Biome b) {
        if (b == null) return Theme.WASTES;
        String k = b.getKey().getKey();
        if (k.contains("crimson")) return Theme.CRIMSON;
        if (k.contains("warped")) return Theme.WARPED;
        if (k.contains("soul")) return Theme.SOUL;
        return Theme.WASTES;
    }

    public Theme theme() {
        return this.theme;
    }

    /**
     * 0.31: Erdmantel unter dem Boden der Vorlage (Stein, Erde, Tuff um die Kirchenkeller) wird Nether-Gelaende statt
     * poliertem Schwarzstein. Nur fuer Vorlagen, die unter dem Boden einen massiven Block haben (Kirche).
     */
    private boolean groundBelow;
    /** 0.31: Sockelmarkierung dieses Ortes. Kein anderer Block der Vorlage darf zu ihr werden. */
    private Material marker;

    public NetherPalette groundBelow(boolean on) {
        this.groundBelow = on;
        return this;
    }

    public NetherPalette marker(Material m) {
        this.marker = m;
        return this;
    }

    /**
     * 0.33: Sichtbare Kellerwaende (Zellen unter dem Boden, die an Luft der Vorlage grenzen) werden wie Mauerwerk
     * umgesetzt, nicht wie Erdmantel. Im Kloster sind Tuff und Andesit Wandsteine der Keller, keine Erde.
     */
    private boolean keepWalls;
    /** 0.33: Wasser der Vorlage (Brunnen) wird zu dieser Fluessigkeit; null = faellt weg (wie bisher). */
    private Material fountain;

    public NetherPalette keepWalls(boolean on) {
        this.keepWalls = on;
        return this;
    }

    public boolean keepsWalls() {
        return this.keepWalls;
    }

    /**
     * 0.99: kopfueber (Kirche an der Hoehlendecke). Nyzel und Pflanzen haben eine Oberseite; an einer Decke sahen die
     * roten Nyzel-Streifen falsch aus. Kopfueber wird Boden zu Netherrack (Seelensandtal: Seelenerde), Pflanzen fallen weg.
     */
    private boolean flipped;

    public NetherPalette flipped(boolean on) {
        this.flipped = on;
        return this;
    }

    public NetherPalette fountain(Material liquid) {
        this.fountain = liquid;
        return this;
    }

    /** Block der Vorlage → Nether-Block (null = Luft). */
    public BlockData apply(BlockData d) {
        return apply(d, false);
    }

    /**
     * 0.32: Aussenhaut der Vorlage unter dem Boden (Rand des Quaders, Unterseite): wird Nether-Gestein, egal was dort
     * steht, damit ein freiliegender Keller wie Fels aussieht. Herz und Sockel bleiben.
     */
    public BlockData skin(BlockData d) {
        if (d == null || !this.groundBelow || this.keep.contains(d.getMaterial())) return apply(d, true);
        return groundBlock(ThreadLocalRandom.current()).createBlockData();
    }

    /** Wie oben; {@code underground}: Zelle liegt unter dem Bodenblock der Vorlage. */
    public BlockData apply(BlockData d, boolean underground) {
        if (d == null) return null;
        Material m = d.getMaterial();
        if (this.keep.contains(m)) return d;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (underground && this.groundBelow) {                                  // 0.31: Erdmantel
            switch (m) {
                case STONE, ANDESITE, TUFF, DIORITE, GRANITE, DIRT, COARSE_DIRT, ROOTED_DIRT, GRASS_BLOCK, PODZOL -> {
                    return groundBlock(r).createBlockData();
                }
                default -> { }
            }
        }
        // zufaellige Einzelfaelle (nicht zwischenspeichern)
        switch (m) {
            case COBBLESTONE, MOSSY_COBBLESTONE -> {
                return (r.nextInt(100) < 6 ? Material.GILDED_BLACKSTONE : Material.BLACKSTONE).createBlockData();
            }
            case STONE_BRICKS -> {
                return (r.nextInt(100) < 15 ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS : Material.POLISHED_BLACKSTONE_BRICKS)
                        .createBlockData();
            }
            case SKELETON_SKULL, SKELETON_WALL_SKULL -> {
                return d;                                                     // 0.99: keine Witherschaedel mehr als Deko
            }
            case WITHER_SKELETON_SKULL, WITHER_SKELETON_WALL_SKULL -> {        // 0.99: auch nicht aus der Vorlage (Festung)
                return convert(d, m.name().toLowerCase(Locale.ROOT), m == Material.WITHER_SKELETON_SKULL
                        ? "skeleton_skull" : "skeleton_wall_skull");
            }
            case SHORT_GRASS, FERN, TALL_GRASS, LARGE_FERN, BUSH, SHORT_DRY_GRASS, TALL_DRY_GRASS, LEAF_LITTER, DEAD_BUSH -> {
                if (d.getAsString().contains("half=upper")) return null;     // obere Haelfte faellt weg
                return plant(r, false);
            }
            case MOSS_CARPET, PALE_MOSS_CARPET -> {
                return r.nextInt(100) < 50 ? plant(r, false) : null;
            }
            case AZALEA, FLOWERING_AZALEA -> {                                   // 0.33: Straeucher im Klostergarten
                return plant(r, true);
            }
            case WHEAT, CARROTS, POTATOES, BEETROOTS -> {                        // 0.33: Gemuesegarten -> Netherwarzen
                try {
                    return Bukkit.createBlockData("minecraft:nether_wart[age=" + r.nextInt(4) + "]");
                } catch (IllegalArgumentException e) {
                    return Material.NETHER_WART.createBlockData();
                }
            }
            default -> { }
        }
        if (Ground.isLeaves(m)) {
            return switch (this.theme) {
                case CRIMSON -> Material.NETHER_WART_BLOCK.createBlockData();
                case WARPED -> Material.WARPED_WART_BLOCK.createBlockData();
                default -> r.nextInt(100) < 40 ? Material.NETHER_WART_BLOCK.createBlockData() : null;
            };
        }
        if (org.bukkit.Tag.FLOWERS.isTagged(m) && !org.bukkit.Tag.LEAVES.isTagged(m)) {
            if (d.getAsString().contains("half=upper")) return null;
            return plant(r, true);
        }
        String in = d.getAsString();
        String out = this.cache.computeIfAbsent(in, this::translate);
        if (out == null) return null;
        if (this.marker != null && m != this.marker
                && out.startsWith(this.marker.getKey().asString())) {               // 0.31: keine falschen Sockel
            out = "minecraft:chiseled_nether_bricks";
        }
        if (out.equals(in)) return d;
        try {
            return Bukkit.createBlockData(out);
        } catch (IllegalArgumentException e) {
            return d;
        }
    }

    /**
     * 0.34: Erdmantel-Block der Vorlage (Stein, Erde, Tuff ...)? Der ist Fuellung, kein Mauerwerk (siehe
     * {@link TemplateIndex}).
     */
    static boolean isMantle(Material m) {
        return switch (m) {
            case STONE, ANDESITE, TUFF, DIORITE, GRANITE, DIRT, COARSE_DIRT, ROOTED_DIRT, GRASS_BLOCK, PODZOL -> true;
            default -> false;
        };
    }

    /** 0.34: Gestein fuer Felssockel und Boeschung (wie der Erdmantel). */
    Material ground(java.util.random.RandomGenerator r) {
        int k = r.nextInt(100);
        if (this.theme == Theme.SOUL) return k < 55 ? Material.NETHERRACK : k < 85 ? Material.SOUL_SOIL : Material.BASALT;
        if (k < 1) return Material.NETHER_QUARTZ_ORE;
        if (k < 2) return Material.NETHER_GOLD_ORE;
        return k < 90 ? Material.NETHERRACK : k < 96 ? Material.BLACKSTONE : Material.BASALT;
    }

    /** 0.34: Oberflaeche des Bodens (Nyzel, Seelenerde, Netherrack), nur wo Luft darueber ist. */
    Material surface() {
        if (this.flipped) return this.theme == Theme.SOUL ? Material.SOUL_SOIL : Material.NETHERRACK;   // 0.99
        return switch (this.theme) {
            case CRIMSON -> Material.CRIMSON_NYLIUM;
            case WARPED -> Material.WARPED_NYLIUM;
            case SOUL -> Material.SOUL_SOIL;
            case WASTES -> Material.NETHERRACK;
        };
    }

    /** 0.31: Gestein fuer den Erdmantel: Netherrack mit Schwarzstein und Basalt, im Seelensandtal Seelenerde. */
    private Material groundBlock(ThreadLocalRandom r) {
        int k = r.nextInt(100);
        if (this.theme == Theme.SOUL) return k < 55 ? Material.NETHERRACK : k < 85 ? Material.SOUL_SOIL : Material.BASALT;
        if (k < 1) return Material.NETHER_QUARTZ_ORE;
        if (k < 2) return Material.NETHER_GOLD_ORE;
        return k < 86 ? Material.NETHERRACK : k < 94 ? Material.BLACKSTONE : Material.BASALT;
    }

    /** Wurzeln, Sprossen oder Pilze passend zum Biom (Blume → Pilz bzw. Wither-Rose). */
    private BlockData plant(ThreadLocalRandom r, boolean flower) {
        if (this.flipped) return null;                                       // 0.99: haengen sonst unter der Decke
        Material m = switch (this.theme) {
            case CRIMSON -> flower ? Material.CRIMSON_FUNGUS : Material.CRIMSON_ROOTS;
            case WARPED -> flower ? Material.WARPED_FUNGUS : r.nextBoolean() ? Material.WARPED_ROOTS : Material.NETHER_SPROUTS;
            case SOUL -> flower ? Material.WITHER_ROSE : null;
            case WASTES -> flower ? (r.nextBoolean() ? Material.WITHER_ROSE : Material.CRIMSON_FUNGUS)
                    : r.nextInt(3) == 0 ? Material.CRIMSON_ROOTS : null;
        };
        return m == null ? null : m.createBlockData();
    }

    private String soil() {
        if (this.flipped) return this.theme == Theme.SOUL ? "soul_soil" : "netherrack";   // 0.99
        return switch (this.theme) {
            // 0.33.1: ohne "minecraft:" (build() setzt es davor). Bis 0.33.0 wurde daraus "minecraft:minecraft:...",
            // das ging nicht, und Gras, Moos und Podsol blieben im Nether stehen.
            case CRIMSON -> "crimson_nylium";
            case WARPED -> "warped_nylium";
            case SOUL -> "soul_soil";
            case WASTES -> "netherrack";
        };
    }

    /** Fester Teil der Umsetzung (je Blockzustand einmal gerechnet). Null = Luft. */
    private String translate(String in) {
        int br = in.indexOf('[');
        String name = (br < 0 ? in : in.substring(0, br)).replace("minecraft:", "");
        String states = br < 0 ? "" : in.substring(br).replace("waterlogged=true", "waterlogged=false");
        if (name.equals("water") && this.fountain != null) {               // 0.33: Brunnen -> Lavabrunnen
            return build(this.fountain.getKey().getKey(), states);
        }
        if (name.startsWith("potted_")) {                                    // 0.33: Blumentoepfe mit Nether-Pflanzen
            return "minecraft:" + switch (this.theme) {
                case CRIMSON -> "potted_crimson_fungus";
                case WARPED -> "potted_warped_fungus";
                case SOUL -> "potted_wither_rose";
                case WASTES -> "potted_crimson_roots";
            };
        }
        String n = direct(name);
        if (n == null) return null;                                             // wird Luft
        if (n.isEmpty()) n = pattern(name);
        if (n.equals(name) && !in.contains("waterlogged=true")) return in;
        return build(n, states);
    }

    /** Einzelne Bloecke: Zielname, null = Luft, "" = nicht hier (Muster pruefen). */
    private String direct(String name) {
        return switch (name) {
            // Boden
            case "grass_block", "moss_block", "pale_moss_block", "podzol", "mycelium" -> soil();
            case "dirt", "coarse_dirt", "rooted_dirt", "mud", "dirt_path" ->
                    this.theme == Theme.SOUL ? "soul_soil" : "netherrack";
            case "farmland" -> "soul_sand";                                    // 0.33: Netherwarzen-Beete
            case "sand", "red_sand" -> "soul_sand";
            case "clay" -> "soul_soil";
            case "snow", "vine", "glow_lichen", "pale_hanging_moss", "lily_pad", "seagrass", "tall_seagrass", "kelp",
                 "kelp_plant", "sweet_berry_bush", "spore_blossom", "water" -> null;
            case "snow_block", "ice", "packed_ice", "blue_ice" -> "basalt";
            // Mauerwerk
            case "mossy_stone_bricks", "cracked_stone_bricks" -> "cracked_polished_blackstone_bricks";
            case "chiseled_stone_bricks" -> "chiseled_polished_blackstone";
            case "stone", "smooth_stone" -> "polished_blackstone";
            case "andesite", "polished_andesite" -> "polished_basalt";
            case "infested_stone_bricks" -> "polished_blackstone_bricks";
            // 0.31: helles Mauerwerk der Kirche (Sandstein, Kalzit, Terrakotta, Ziegeldach) wird dunkel und glutrot
            case "smooth_sandstone", "sandstone", "mud_bricks", "polished_tuff", "tuff_bricks" -> "polished_blackstone_bricks";
            case "cut_sandstone" -> "polished_blackstone";
            case "chiseled_sandstone", "chiseled_red_sandstone", "chiseled_tuff_bricks" -> "chiseled_nether_bricks";
            case "white_terracotta", "terracotta", "granite", "polished_granite" -> "nether_bricks";
            case "calcite" -> "smooth_basalt";
            case "bricks" -> "red_nether_bricks";
            case "packed_mud" -> "netherrack";
            case "tuff" -> "blackstone";
            // 0.33: helles Mauerwerk des Klosters (Quarz, Diorit, roter Sandstein, Kupferdaecher, Farbputz)
            case "smooth_quartz", "quartz_block", "quartz_bricks" -> "polished_blackstone";
            case "chiseled_quartz_block" -> "chiseled_nether_bricks";
            case "quartz_pillar" -> "polished_basalt";
            case "diorite" -> "basalt";
            case "polished_diorite" -> "smooth_basalt";
            case "smooth_red_sandstone", "red_sandstone", "cut_red_sandstone" -> "red_nether_bricks";
            case "light_blue_terracotta", "blue_terracotta", "cyan_terracotta" -> "orange_terracotta";
            case "cut_copper", "exposed_cut_copper", "weathered_cut_copper", "oxidized_cut_copper", "waxed_cut_copper",
                 "waxed_exposed_cut_copper", "waxed_weathered_cut_copper", "waxed_oxidized_cut_copper" -> "nether_bricks";
            // Licht
            case "lantern" -> "soul_lantern";
            case "torch" -> "soul_torch";
            case "wall_torch" -> "soul_wall_torch";
            case "campfire" -> "soul_campfire";
            default -> "";
        };
    }

    /** Ganze Blockfamilien: Treppen, Stufen, Mauern aus Stein/Bruchstein, alles Holz. */
    private String pattern(String name) {
        // nur am Anfang ersetzen und nur einmal (sonst wird aus "polished_blackstone_brick_" noch einmal etwas)
        String n = name;
        for (String[] r : PREFIXES) {
            if (n.startsWith(r[0])) {
                n = r[1] + n.substring(r[0].length());
                break;
            }
        }
        // 0.31: kuehle Fensterfarben werden zu Glut (blau → rot, hellblau → orange, tuerkis → magenta, gruen → gelb/rot)
        // 0.33: ebenso Beton und Wolle (Farbakzente im Kloster)
        if (n.contains("stained_glass") || n.endsWith("_concrete") || n.endsWith("_wool")) {
            for (String[] c : GLASS) {
                if (n.startsWith(c[0] + "_")) return c[1] + n.substring(c[0].length());
            }
            return n;
        }
        // 0.33: Kupferdaecher (Stufen, Treppen) werden Netherziegel
        String cu = n.startsWith("waxed_") ? n.substring(6) : n;
        for (String age : new String[] {"exposed_", "weathered_", "oxidized_"}) {
            if (cu.startsWith(age)) cu = cu.substring(age.length());
        }
        if (cu.startsWith("cut_copper_")) return "nether_brick_" + cu.substring("cut_copper_".length());
        String wood = this.theme == Theme.WARPED ? "warped" : "crimson";
        for (String w : WOODS) {
            if (n.equals(w + "_log")) return wood + "_stem";
            if (n.equals(w + "_wood")) return wood + "_hyphae";
            if (n.equals("stripped_" + w + "_log")) return "stripped_" + wood + "_stem";
            if (n.equals("stripped_" + w + "_wood")) return "stripped_" + wood + "_hyphae";
            if (n.startsWith(w + "_") && WOOD_PARTS.contains(n.substring(w.length() + 1))) return wood + "_" + n.substring(w.length() + 1);
        }
        return n;
    }

    /** Stein-Familien (Treppen, Stufen, Mauern, Knoepfe, Druckplatten): laengere Vorsilben zuerst. */
    private static final String[][] PREFIXES = {
            {"mossy_stone_brick_", "polished_blackstone_brick_"}, {"stone_brick_", "polished_blackstone_brick_"},
            {"mossy_cobblestone_", "blackstone_"}, {"cobblestone_", "blackstone_"},
            {"smooth_stone_", "polished_blackstone_"}, {"polished_andesite_", "polished_blackstone_"},
            {"andesite_", "polished_blackstone_"}, {"stone_", "polished_blackstone_"},
            // 0.31: Kirche
            {"smooth_sandstone_", "polished_blackstone_brick_"}, {"cut_sandstone_", "polished_blackstone_"},
            {"sandstone_", "polished_blackstone_"}, {"mud_brick_", "polished_blackstone_brick_"}, {"brick_", "red_nether_brick_"},
            {"polished_granite_", "nether_brick_"}, {"granite_", "nether_brick_"}, {"tuff_brick_", "polished_blackstone_brick_"},
            {"polished_tuff_", "polished_blackstone_"}, {"tuff_", "blackstone_"},
            // 0.33: Kloster
            {"smooth_quartz_", "polished_blackstone_"}, {"quartz_", "polished_blackstone_"},
            {"polished_diorite_", "polished_blackstone_"}, {"diorite_", "blackstone_"},
            {"smooth_red_sandstone_", "red_nether_brick_"}, {"cut_red_sandstone_", "red_nether_brick_"},
            {"red_sandstone_", "red_nether_brick_"}};

    /** 0.31: Glasfarben (Vorsilbe, neue Vorsilbe). */
    private static final String[][] GLASS = {{"light_blue", "orange"}, {"blue", "red"}, {"cyan", "magenta"},
            {"lime", "yellow"}, {"green", "red"}, {"white", "gray"}};

    /** Laengere Namen zuerst, damit dark_oak nicht als oak erkannt wird. */
    private static final String[] WOODS = {"dark_oak", "pale_oak", "oak", "spruce", "birch", "jungle", "acacia", "mangrove", "cherry"};
    private static final Set<String> WOOD_PARTS = Set.of("planks", "stairs", "slab", "fence", "fence_gate", "door", "trapdoor",
            "button", "pressure_plate", "sign", "wall_sign", "hanging_sign", "wall_hanging_sign");

    /** Mit den alten Zustaenden, wenn sie zum neuen Block passen, sonst ohne. */
    private static String build(String name, String states) {
        String full = "minecraft:" + name + states;
        try {
            Bukkit.createBlockData(full);
            return full;
        } catch (IllegalArgumentException e) {
            return "minecraft:" + name;
        }
    }

    private static BlockData convert(BlockData d, String from, String to) {
        try {
            return Bukkit.createBlockData(d.getAsString().replace("minecraft:" + from, "minecraft:" + to));
        } catch (IllegalArgumentException e) {
            return d;
        }
    }
}
