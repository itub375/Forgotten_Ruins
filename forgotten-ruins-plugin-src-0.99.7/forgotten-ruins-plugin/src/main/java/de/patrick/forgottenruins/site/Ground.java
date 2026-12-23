package de.patrick.forgottenruins.site;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

/** Was ist gewachsener Boden, was Pflanze, was Baum? Gemeinsam fuer Platzsuche, Gelaendeformung und Baeume. */
final class Ground {

    private Ground() {}

    /**
     * Ergebnis einer Bodenabfrage: Hoehe des obersten Bodenblocks, darueber Wasser? Oberflaechenblock.
     * {@code built}: ueber dem Boden steht etwas Gebautes (dann bleibt die Saeule unberuehrt).
     */
    record Column(int top, boolean water, Material surface, boolean snow, boolean built, boolean roof) {
        Column(int top, boolean water, Material surface, boolean snow, boolean built) {
            this(top, water, surface, snow, built, false);
        }
    }

    /**
     * 0.30 (NE1): Nether-Saeule. Der Nether hat eine Decke aus Grundgestein, die Hoehenkarte zeigt dorthin. Gesucht wird
     * deshalb von {@code startY} (knapp ueber der erwarteten Bodenhoehe) nach unten. Steckt {@code startY} schon im
     * Fels (Decke oder Hang zu tief), kommt {@code roof = true} zurueck: dort passt kein Ort hin. Lava zaehlt wie
     * Wasser (der Ort wird dort nicht gebaut).
     */
    static Column netherColumn(World w, int x, int z, int startY) {
        int y = Math.min(startY, w.getMaxHeight() - 1);
        Block first = w.getBlockAt(x, y, z);
        Material fm = first.getType();
        if (!fm.isAir() && !isPlant(first) && !isLog(fm) && !isHugeMushroom(fm) && fm.isSolid()) {
            return new Column(y, false, fm, false, isBuilt(fm), true);
        }
        int min = Math.max(w.getMinHeight(), y - 48);
        boolean wet = false;
        for (; y > min; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m == Material.LAVA || m == Material.WATER) {
                wet = true;
                continue;
            }
            if (isSoil(m)) return new Column(y, wet, m, false, false);
            if (isBuilt(m)) return new Column(y, wet, m, false, true);
            if (m.isAir() || isLog(m) || isLeaves(m) || isHugeMushroom(m) || isPlant(b)) continue;
            if (m.isSolid()) return new Column(y, wet, m, false, false);
        }
        return new Column(y, true, Material.NETHERRACK, false, false);   // nichts gefunden: Lavasee oder Abgrund
    }

    /** 0.30: Saeule je nach Welt (Nether ab {@code netherStart} nach unten, sonst von der Hoehenkarte). */
    static Column column(World w, int x, int z, int netherStart) {
        return w.getEnvironment() == World.Environment.NETHER ? netherColumn(w, x, z, netherStart) : column(w, x, z);
    }

    /**
     * Oberster gewachsener Boden einer Saeule (Erde, Stein, Sand ...), Baeume, Pflanzen und Schnee zaehlen nicht.
     * Wasser darueber wird gemerkt. Der Chunk muss geladen sein.
     */
    static Column column(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        int min = Math.max(w.getMinHeight(), y - 48);
        boolean water = false, snow = false;
        for (; y > min; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m == Material.WATER || m == Material.BUBBLE_COLUMN || m == Material.KELP || m == Material.KELP_PLANT
                    || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS) {
                water = true;
                continue;
            }
            if (m == Material.ICE || m == Material.FROSTED_ICE) {      // zugefrorener See zaehlt als Wasser
                water = true;
                continue;
            }
            if (m == Material.SNOW) {
                snow = true;
                continue;
            }
            if (isSoil(m)) return new Column(y, water, m, snow, false);
            if (isBuilt(m)) return new Column(y, water, m, snow, true);   // Mauer, Weg, Bauwerk
            if (m.isAir() || isLog(m) || isLeaves(m) || isPlant(b)) continue;
            if (m.isSolid()) return new Column(y, water, m, snow, false); // sonstiges Natuerliches (Felsbrocken, Fossil ...)
            // nicht fest und nicht bekannt (Spinnennetz, Dekoration): weiter nach unten
        }
        return new Column(y, water, Material.GRASS_BLOCK, snow, false);
    }

    /**
     * Von Menschen (oder Dorf, Ruine, Spieler) Gebautes. Nur das macht eine Saeule unantastbar; alles andere Feste
     * gilt als Boden. Bis 0.12.0-d war es umgekehrt (alles Unbekannte = gebaut), dann wurde jede Stelle verworfen.
     */
    static boolean isBuilt(Material m) {
        if (Tag.PLANKS.isTagged(m) || Tag.WOOL.isTagged(m) || Tag.WOOL_CARPETS.isTagged(m) || Tag.STAIRS.isTagged(m)
                || Tag.SLABS.isTagged(m) || Tag.WALLS.isTagged(m) || Tag.FENCES.isTagged(m) || Tag.FENCE_GATES.isTagged(m)
                || Tag.DOORS.isTagged(m) || Tag.TRAPDOORS.isTagged(m) || Tag.BEDS.isTagged(m) || Tag.BANNERS.isTagged(m)
                || Tag.ALL_SIGNS.isTagged(m) || Tag.CANDLES.isTagged(m) || Tag.STONE_BRICKS.isTagged(m)) return true;
        String n = m.name();
        if (n.contains("BRICK") || n.contains("GLASS") || n.startsWith("POLISHED_") || n.startsWith("CUT_")
                || n.startsWith("CHISELED_") || n.contains("CONCRETE") || n.contains("GLAZED") || n.contains("LANTERN")
                || n.contains("TORCH") || n.contains("CHEST") || n.endsWith("_RAIL") || n.equals("RAIL")
                || n.startsWith("SMOOTH_STONE") || n.startsWith("STRIPPED_")) return true;
        return switch (m) {
            case DIRT_PATH, FARMLAND, COBBLESTONE, HAY_BLOCK, CRAFTING_TABLE, FURNACE, SMOKER, BLAST_FURNACE, COMPOSTER,
                 LECTERN, BARREL, BELL, ANVIL, CAULDRON, WATER_CAULDRON, GRINDSTONE, STONECUTTER, LOOM, CARTOGRAPHY_TABLE,
                 FLETCHING_TABLE, SMITHING_TABLE, BOOKSHELF, CHISELED_BOOKSHELF, IRON_BARS, LADDER, SCAFFOLDING,
                 FLOWER_POT, TERRACOTTA, SPAWNER, TNT, TARGET, BEEHIVE, QUARTZ_BLOCK, QUARTZ_PILLAR, IRON_BLOCK,
                 GOLD_BLOCK, DIAMOND_BLOCK, EMERALD_BLOCK, LAPIS_BLOCK, REDSTONE_BLOCK, COAL_BLOCK -> true;
            default -> false;
        };
    }

    /** 0.32.1: Abstand zum Grundgestein im Nether, in dem das Plugin nie etwas veraendert (Decke oben, Boden unten). */
    static final int BEDROCK_GUARD = 6;

    /**
     * 0.32.1: Darf dieser Block auf keinen Fall veraendert werden? Grundgestein immer; im Nether ausserdem alles ab
     * {@link #BEDROCK_GUARD} Bloecke unter der Grundgestein-Decke (logische Hoehe) und knapp ueber dem Boden der Welt.
     */
    static boolean isProtected(Block b) {
        if (b.getType() == Material.BEDROCK) return true;
        World w = b.getWorld();
        if (w.getEnvironment() != World.Environment.NETHER) return false;
        int y = b.getY();
        return y >= w.getLogicalHeight() - BEDROCK_GUARD || y <= w.getMinHeight() + BEDROCK_GUARD - 1;
    }

    /** 0.34: Nether-Hoehe des Ortes (logische Hoehe 128, Boden 0). Wie {@link #isProtected} ohne Block. */
    static final int NETHER_TOP = 128 - BEDROCK_GUARD - 1, NETHER_BOTTOM = BEDROCK_GUARD;

    /** 0.34: Darf im Nether auf dieser Hoehe nichts veraendert werden (Grundgestein-Decke und -Boden)? */
    static boolean isProtectedNether(int y) {
        return y > NETHER_TOP || y < NETHER_BOTTOM;
    }

    static boolean isSoil(Material m) {
        if (Tag.DIRT.isTagged(m) || Tag.BASE_STONE_OVERWORLD.isTagged(m) || Tag.SAND.isTagged(m)
                || Tag.STONE_ORE_REPLACEABLES.isTagged(m) || Tag.TERRACOTTA.isTagged(m)) return true;
        if (m.name().endsWith("_ORE")) return true;
        return switch (m) {
            case GRASS_BLOCK, DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM, STONE, GRANITE, DIORITE, ANDESITE, TUFF,
                 DEEPSLATE, SAND, RED_SAND, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL,               // auch ohne Tags sicher
                 GRAVEL, CLAY, SNOW_BLOCK, POWDER_SNOW, CALCITE, DRIPSTONE_BLOCK, MOSS_BLOCK, PALE_MOSS_BLOCK, MUD,
                 SANDSTONE, RED_SANDSTONE, SMOOTH_BASALT, PACKED_ICE, BLUE_ICE, ICE,
                 MOSSY_COBBLESTONE,                                             // Felsbrocken der Taiga
                 NETHERRACK, SOUL_SAND, SOUL_SOIL, CRIMSON_NYLIUM, WARPED_NYLIUM, BASALT, BLACKSTONE, MAGMA_BLOCK,
                 GLOWSTONE, ANCIENT_DEBRIS -> true;                             // 0.30: Nether-Boden
            default -> false;
        };
    }

    /** Kleine Pflanzen, Schnee, Pilze, Wasserpflanzen: duerfen ueberschrieben oder entfernt werden. */
    static boolean isPlant(Block b) {
        return isPlantType(b.getType());
    }

    /** 0.34: wie {@link #isPlant(Block)}, nur nach dem Material (auch ohne Welt). */
    static boolean isPlantType(Material m) {
        if (Tag.REPLACEABLE.isTagged(m) || Tag.FLOWERS.isTagged(m) || Tag.SAPLINGS.isTagged(m)
                || Tag.CAVE_VINES.isTagged(m) || Tag.CROPS.isTagged(m)) return true;
        return switch (m) {
            case BAMBOO, SUGAR_CANE, CACTUS, PUMPKIN, MELON, SWEET_BERRY_BUSH, COCOA, MOSS_CARPET, PALE_MOSS_CARPET,
                 PALE_HANGING_MOSS, POINTED_DRIPSTONE, BROWN_MUSHROOM, RED_MUSHROOM, BIG_DRIPLEAF, BIG_DRIPLEAF_STEM,
                 SMALL_DRIPLEAF, SPORE_BLOSSOM, AZALEA, FLOWERING_AZALEA, LILY_PAD, KELP, KELP_PLANT, SEAGRASS,
                 TALL_SEAGRASS, BUBBLE_COLUMN, WATER, LAVA, SNOW, BROWN_MUSHROOM_BLOCK, RED_MUSHROOM_BLOCK,
                 MUSHROOM_STEM, LEAF_LITTER, FIREFLY_BUSH, BUSH, SHORT_DRY_GRASS, TALL_DRY_GRASS, CACTUS_FLOWER,
                 WILDFLOWERS, PINK_PETALS, RESIN_CLUMP, GLOW_LICHEN, VINE, BEE_NEST,
                 CRIMSON_ROOTS, WARPED_ROOTS, NETHER_SPROUTS, CRIMSON_FUNGUS, WARPED_FUNGUS, WEEPING_VINES,
                 WEEPING_VINES_PLANT, TWISTING_VINES, TWISTING_VINES_PLANT, FIRE, SOUL_FIRE, NETHER_WART -> true;   // 0.30
            default -> false;
        };
    }

    /** Stamm eines gewachsenen Baums (auch Mangroven- und Pilzstiele). */
    static boolean isLog(Material m) {
        String n = m.name();
        if (!n.startsWith("STRIPPED_") && (n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") && !n.equals("MUSHROOM_STEM")
                || n.endsWith("_HYPHAE"))) return true;
        return Tag.LOGS.isTagged(m) || m == Material.MANGROVE_ROOTS || m == Material.MUDDY_MANGROVE_ROOTS
                || m == Material.CREAKING_HEART;
    }

    /** 0.24.1: Riesenpilz (Stiel und Hut), 0.30 auch Nether-Riesenpilze. Wird wie ein Baum nur ganz oder gar nicht entfernt. */
    static boolean isHugeMushroom(Material m) {
        // 0.30: Hut der Nether-Riesenpilze (Warzenblock, Schroomlicht) wie ein Pilzhut, der Stiel zaehlt als Stamm
        return m == Material.RED_MUSHROOM_BLOCK || m == Material.BROWN_MUSHROOM_BLOCK || m == Material.MUSHROOM_STEM
                || m == Material.NETHER_WART_BLOCK || m == Material.WARPED_WART_BLOCK || m == Material.SHROOMLIGHT;
    }

    /** Natuerliches Laub (nicht vom Spieler oder der Vorlage fest gesetzt). */
    static boolean isWildLeaves(Block b) {
        BlockData d = b.getBlockData();
        return d instanceof Leaves l && !l.isPersistent();
    }

    static boolean isLeaves(Material m) {
        return Tag.LEAVES.isTagged(m) || m.name().endsWith("_LEAVES");
    }

    /** Darf beim Auffuellen ueberschrieben werden (auch der Fuss eines Stamms, der dann im Boden steckt). */
    static boolean isFillable(Block b) {
        Material m = b.getType();
        return m.isAir() || isPlant(b) || isLeaves(m) || isLog(m);
    }

    /** Untergrund, auf dem etwas stehen kann (kein Laub, keine Pflanze, keine Fluessigkeit). */
    static boolean isFirm(Block b) {
        Material m = b.getType();
        if (m.isAir() || isLeaves(m) || b.isLiquid()) return false;
        if (isPlant(b)) return false;
        return m.isSolid() || isLog(m);
    }

    /** Oberflaeche, die auf aufgefuelltem oder abgetragenem Boden liegen soll (wie vorher an dieser Stelle). */
    static Material surfaceFor(Material original, boolean nether) {
        if (nether && (original == Material.GRASS_BLOCK || isSoil(original) && surfaceFor(original) == Material.GRASS_BLOCK)) {
            return Material.NETHERRACK;
        }
        return surfaceFor(original);
    }

    /** Tiefer Fuellstein: Stein/Andesit, im Nether Netherrack mit etwas Schwarzstein. */
    static Material deepFill(boolean nether, java.util.Random r) {
        if (nether) return r.nextInt(10) < 8 ? Material.NETHERRACK : Material.BLACKSTONE;
        return r.nextInt(10) < 8 ? Material.STONE : Material.ANDESITE;
    }

    static Material surfaceFor(Material original) {
        return switch (original) {
            case GRASS_BLOCK, PODZOL, MYCELIUM, COARSE_DIRT, ROOTED_DIRT, MOSS_BLOCK, PALE_MOSS_BLOCK, DIRT, MUD,
                 SAND, RED_SAND, GRAVEL, SNOW_BLOCK -> original;
            case STONE, ANDESITE, DIORITE, GRANITE, TUFF, DEEPSLATE, CALCITE -> Material.GRASS_BLOCK;
            // 0.30: Nether-Boden bleibt, was er war
            case NETHERRACK, CRIMSON_NYLIUM, WARPED_NYLIUM, SOUL_SOIL, BLACKSTONE, BASALT -> original;
            case SOUL_SAND -> Material.SOUL_SOIL;
            case MAGMA_BLOCK, GLOWSTONE, ANCIENT_DEBRIS, NETHER_QUARTZ_ORE, NETHER_GOLD_ORE -> Material.NETHERRACK;
            default -> Material.GRASS_BLOCK;
        };
    }

    /** Unter der Oberflaeche: Erde (Sand bleibt Sand). */
    static Material subsoilFor(Material surface) {
        return switch (surface) {
            case SAND -> Material.SAND;
            case RED_SAND -> Material.RED_SAND;
            case GRAVEL -> Material.GRAVEL;
            case SOUL_SOIL, SOUL_SAND -> Material.SOUL_SOIL;                   // 0.30: Nether
            case NETHERRACK, CRIMSON_NYLIUM, WARPED_NYLIUM -> Material.NETHERRACK;
            case BLACKSTONE -> Material.BLACKSTONE;
            case BASALT -> Material.BASALT;
            default -> Material.DIRT;
        };
    }
}
