package org.bukkit;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/** Blockzustand als Proxy: Material plus Eigenschaften; Schnittstellen (Treppe, Richtung ...) nach dem Namen. */
public final class MockBlockData implements InvocationHandler {
    final Material m;
    final TreeMap<String, String> props;

    private MockBlockData(Material m, TreeMap<String, String> props) {
        this.m = m;
        this.props = props;
    }

    public static BlockData of(Material m, TreeMap<String, String> props) {
        List<Class<?>> ifs = new ArrayList<>();
        ifs.add(BlockData.class);
        String n = m.name();
        if (n.endsWith("_STAIRS")) ifs.add(org.bukkit.block.data.type.Stairs.class);
        else if (n.equals("BELL")) ifs.add(org.bukkit.block.data.type.Bell.class);
        else if (n.endsWith("CHEST") || n.endsWith("WALL_TORCH") || n.endsWith("_DOOR") || n.endsWith("_TRAPDOOR") || n.equals("LECTERN")
                || n.endsWith("FURNACE") || n.equals("LADDER") || n.endsWith("WALL_SKULL") || n.endsWith("WALL_HEAD") || n.equals("BARREL")
                || n.endsWith("FENCE_GATE") || n.endsWith("_BED") || n.contains("WALL_SIGN") || n.endsWith("CAMPFIRE")
                || n.equals("CARVED_PUMPKIN") || n.equals("JACK_O_LANTERN") || n.equals("ANVIL") || n.equals("LOOM"))
            ifs.add(org.bukkit.block.data.Directional.class);
        if (n.endsWith("CANDLE")) ifs.add(org.bukkit.block.data.type.Candle.class);
        if (n.endsWith("LANTERN") && !n.equals("JACK_O_LANTERN")) ifs.add(org.bukkit.block.data.type.Lantern.class);
        if (n.endsWith("_LEAVES")) ifs.add(org.bukkit.block.data.type.Leaves.class);
        if (n.endsWith("CAMPFIRE") || n.endsWith("FURNACE")) ifs.add(org.bukkit.block.data.Lightable.class);
        return (BlockData) Proxy.newProxyInstance(MockBlockData.class.getClassLoader(), ifs.toArray(new Class<?>[0]),
                new MockBlockData(m, props));
    }

    public static Material material(Object d) {
        return ((MockBlockData) Proxy.getInvocationHandler(d)).m;
    }

    @Override
    public Object invoke(Object self, Method method, Object[] a) {
        String name = method.getName();
        switch (name) {
            case "getMaterial": return this.m;
            case "getAsString": {
                StringBuilder sb = new StringBuilder("minecraft:" + this.m.name().toLowerCase(Locale.ROOT));
                if (!this.props.isEmpty()) {
                    sb.append('[');
                    boolean first = true;
                    for (var e : this.props.entrySet()) {
                        if (!first) sb.append(',');
                        sb.append(e.getKey()).append('=').append(e.getValue());
                        first = false;
                    }
                    sb.append(']');
                }
                return sb.toString();
            }
            case "clone": return of(this.m, new TreeMap<>(this.props));
            case "rotate", "mirror": return null;
            case "toString": return "Mock[" + this.m + this.props + "]";
            case "hashCode": return System.identityHashCode(self);
            case "equals": return self == a[0];
            case "setFacing": this.props.put("facing", a[0].toString().toLowerCase(Locale.ROOT)); return null;
            case "getFacing": return BlockFace.valueOf(this.props.getOrDefault("facing", "north").toUpperCase(Locale.ROOT));
            case "getFaces": return EnumSet.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);
            case "setHalf": this.props.put("half", a[0].toString().toLowerCase(Locale.ROOT)); return null;
            case "setHanging": this.props.put("hanging", String.valueOf(a[0])); return null;
            case "isHanging": return "true".equals(this.props.get("hanging"));
            case "setCandles": this.props.put("candles", String.valueOf(a[0])); return null;
            case "setLit": this.props.put("lit", String.valueOf(a[0])); return null;
            case "isLit": return "true".equals(this.props.get("lit"));
            case "setAttachment": this.props.put("attachment", a[0].toString().toLowerCase(Locale.ROOT)); return null;
            case "isPersistent": return false;
            case "isOccluding": return this.m.isOccluding();
            default:
                Class<?> r = method.getReturnType();
                if (r == boolean.class) return false;
                if (r == int.class) return 0;
                if (r == float.class) return 0f;
                return null;
        }
    }
}
