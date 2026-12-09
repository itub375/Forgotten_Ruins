import de.patrick.forgottenruins.site.NetherVillage;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Vorschau SH20: Nether-Dorf als Blockliste (Bauplan x, Vorlagen-y = 1 + Hoehe, Bauplan z, Block). Aufruf: Dump <seed> <thema> <datei> */
public final class Dump {
    public static void main(String[] a) throws Exception {
        long seed = Long.parseLong(a[0]);
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(a[2])))) {
            List<NetherVillage.Chest> c = NetherVillage.build(seed, a[1], (x, y, z, b) -> out.println(x + " " + (1 + y) + " " + z + " " + b));
            System.out.println(c.size() + " Truhen");
        }
    }
}
