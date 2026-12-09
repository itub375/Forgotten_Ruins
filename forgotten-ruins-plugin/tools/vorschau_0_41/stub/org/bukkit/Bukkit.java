package org.bukkit;

import org.bukkit.block.data.BlockData;

/** Nachbildung fuer die Vorschau ohne Server (0.34): nur Blockzustaende. */
public final class Bukkit {
    private Bukkit() {}

    public static BlockData createBlockData(Material m) {
        return MockBlockData.of(m, new java.util.TreeMap<>());
    }

    public static BlockData createBlockData(Material m, String data) {
        return createBlockData("minecraft:" + m.name().toLowerCase() + (data == null ? "" : data));
    }

    public static BlockData createBlockData(String s) {
        String n = s.startsWith("minecraft:") ? s.substring(10) : s;
        int br = n.indexOf('[');
        String name = br < 0 ? n : n.substring(0, br);
        Material m;
        try {
            m = Material.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unbekannter Block: " + s);
        }
        java.util.TreeMap<String, String> props = new java.util.TreeMap<>();
        if (br >= 0) {
            for (String kv : n.substring(br + 1, n.length() - 1).split(",")) {
                if (kv.isBlank()) continue;
                String[] p = kv.split("=", 2);
                props.put(p[0].trim(), p.length > 1 ? p[1].trim() : "");
            }
        }
        return MockBlockData.of(m, props);
    }
}
