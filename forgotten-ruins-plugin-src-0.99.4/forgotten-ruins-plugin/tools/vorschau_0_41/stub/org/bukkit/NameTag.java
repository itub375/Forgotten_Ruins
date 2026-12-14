package org.bukkit;

import java.util.Set;

/** Tag-Nachbildung: entscheidet nach dem Materialnamen (nur die Tags, die das Plugin abfragt, genauer). */
final class NameTag implements Tag<Material> {
    private final String tag;

    NameTag(String tag) {
        this.tag = tag;
    }

    private static final Set<String> FLOWERS = Set.of("DANDELION", "POPPY", "BLUE_ORCHID", "ALLIUM", "AZURE_BLUET", "OXEYE_DAISY",
            "CORNFLOWER", "LILY_OF_THE_VALLEY", "WITHER_ROSE", "SUNFLOWER", "LILAC", "ROSE_BUSH", "PEONY", "TORCHFLOWER",
            "PITCHER_PLANT", "PINK_PETALS", "FLOWERING_AZALEA", "FLOWERING_AZALEA_LEAVES", "CHERRY_LEAVES", "WILDFLOWERS",
            "OPEN_EYEBLOSSOM", "CLOSED_EYEBLOSSOM", "CACTUS_FLOWER", "MANGROVE_PROPAGULE", "SPORE_BLOSSOM", "CHORUS_FLOWER");
    private static final Set<String> REPLACEABLE = Set.of("AIR", "CAVE_AIR", "VOID_AIR", "WATER", "LAVA", "SHORT_GRASS", "FERN",
            "DEAD_BUSH", "VINE", "GLOW_LICHEN", "TALL_GRASS", "LARGE_FERN", "SNOW", "FIRE", "SOUL_FIRE", "CRIMSON_ROOTS", "WARPED_ROOTS",
            "NETHER_SPROUTS", "SEAGRASS", "TALL_SEAGRASS", "BUSH", "SHORT_DRY_GRASS", "TALL_DRY_GRASS", "LEAF_LITTER", "STRUCTURE_VOID",
            "LIGHT", "HANGING_ROOTS", "RESIN_CLUMP");

    @Override
    public boolean isTagged(Material m) {
        String n = m.name();
        return switch (this.tag) {
            case "FLOWERS" -> FLOWERS.contains(n) || n.endsWith("_TULIP");
            case "LEAVES" -> n.endsWith("_LEAVES");
            case "LOGS", "LOGS_THAT_BURN" -> n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") && !n.equals("MUSHROOM_STEM")
                    && !n.contains("MELON") && !n.contains("PUMPKIN") || n.endsWith("_HYPHAE");
            case "PLANKS" -> n.endsWith("_PLANKS");
            case "STAIRS" -> n.endsWith("_STAIRS");
            case "SLABS" -> n.endsWith("_SLAB");
            case "WALLS" -> n.endsWith("_WALL") && !n.contains("SIGN") && !n.contains("TORCH") && !n.contains("BANNER") && !n.contains("FAN");
            case "FENCES" -> n.endsWith("_FENCE");
            case "FENCE_GATES" -> n.endsWith("_FENCE_GATE");
            case "DOORS" -> n.endsWith("_DOOR");
            case "TRAPDOORS" -> n.endsWith("_TRAPDOOR");
            case "BEDS" -> n.endsWith("_BED");
            case "BANNERS" -> n.endsWith("_BANNER");
            case "ALL_SIGNS" -> n.contains("SIGN");
            case "CANDLES" -> n.endsWith("CANDLE");
            case "WOOL" -> n.endsWith("_WOOL");
            case "WOOL_CARPETS" -> n.endsWith("_CARPET") && !n.contains("MOSS");
            case "STONE_BRICKS" -> n.equals("STONE_BRICKS") || n.equals("MOSSY_STONE_BRICKS") || n.equals("CRACKED_STONE_BRICKS")
                    || n.equals("CHISELED_STONE_BRICKS");
            case "DIRT" -> Set.of("DIRT", "GRASS_BLOCK", "PODZOL", "COARSE_DIRT", "MYCELIUM", "ROOTED_DIRT", "MOSS_BLOCK", "MUD",
                    "MUDDY_MANGROVE_ROOTS", "PALE_MOSS_BLOCK").contains(n);
            case "BASE_STONE_OVERWORLD" -> Set.of("STONE", "GRANITE", "DIORITE", "ANDESITE", "TUFF", "DEEPSLATE").contains(n);
            case "BASE_STONE_NETHER" -> Set.of("NETHERRACK", "BASALT", "BLACKSTONE").contains(n);
            case "SAND" -> n.equals("SAND") || n.equals("RED_SAND") || n.equals("SUSPICIOUS_SAND");
            case "STONE_ORE_REPLACEABLES" -> Set.of("STONE", "GRANITE", "DIORITE", "ANDESITE").contains(n);
            case "TERRACOTTA" -> n.endsWith("TERRACOTTA") && !n.contains("GLAZED");
            case "REPLACEABLE" -> REPLACEABLE.contains(n);
            case "SAPLINGS" -> n.endsWith("_SAPLING") || n.equals("MANGROVE_PROPAGULE") || n.equals("AZALEA") || n.equals("FLOWERING_AZALEA");
            case "CAVE_VINES" -> n.equals("CAVE_VINES") || n.equals("CAVE_VINES_PLANT");
            case "CROPS" -> Set.of("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "MELON_STEM", "PUMPKIN_STEM", "TORCHFLOWER_CROP",
                    "PITCHER_CROP").contains(n);
            default -> false;
        };
    }

    @Override
    public Set<Material> getValues() {
        return Set.of();
    }

    @Override
    public NamespacedKey getKey() {
        return NamespacedKey.minecraft(this.tag.toLowerCase());
    }
}
