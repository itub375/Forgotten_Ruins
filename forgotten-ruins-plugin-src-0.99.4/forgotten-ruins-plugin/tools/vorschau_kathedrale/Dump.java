import de.patrick.forgottenruins.dimension.CathedralBuilder;
import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.Material;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class Dump {
    public static void main(String[] a) throws IOException {
        Map<String, String> m = new HashMap<>(1 << 20);
        if (a.length > 2) CathedralBuilder.balconyStyle(a[2], a.length > 3 ? a[3] : "");
        CathedralBuilder.Result r = CathedralBuilder.build(DimensionKind.HEAVEN, 0, (x, z) -> -1, 120, new CathedralBuilder.Sink() {
            public void set(int x, int y, int z, Material mat) { put(x, y, z, "minecraft:" + mat.name().toLowerCase()); }
            public void data(int x, int y, int z, String d) { put(x, y, z, d); }
            void put(int x, int y, int z, String b) {
                String k = x + " " + y + " " + z;
                if (b.equals("minecraft:air") || b.startsWith("minecraft:light[")) m.remove(k); else m.put(k, b);
            }
        });
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(a[0])))) {
            for (var e : m.entrySet()) out.println(e.getKey() + " " + e.getValue());
        }
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(a[1])))) {
            out.println("floor " + r.floor());
            for (var s : r.balconies()) out.println("B " + s.x() + " " + s.y() + " " + s.z() + " " + s.yaw());
            for (var s : r.choir()) out.println("C " + s.x() + " " + s.y() + " " + s.z() + " " + s.yaw());
            for (var d : r.doors()) out.println("D " + d.x() + " " + d.y() + " " + d.z());
        }
        System.out.println(m.size() + " Bloecke, " + r.balconies().size() + " Balkonplaetze, " + r.choir().size() + " Chorplaetze, " + r.doors().size() + " Torzellen, gate " + r.gateCells().size());
    }
}
