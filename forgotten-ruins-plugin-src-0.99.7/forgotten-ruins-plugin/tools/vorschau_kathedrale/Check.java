import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import java.nio.file.*; import java.util.*;
public final class Check { public static void main(String[] a) throws Exception {
  int in=0, out=0, inner=0; Set<String> tors=new TreeSet<>();
  for (String l : Files.readAllLines(Path.of("spots.txt"))) { String[] p=l.split(" "); if(!p[0].equals("D")) continue;
    int x=Integer.parseInt(p[1]), z=Integer.parseInt(p[3]);
    if (CathedralPlan.inArena(x+0.5,z+0.5)) in++; else out++;
    boolean nz = CathedralPlan.inArena(x+0.5, z-2+0.5), nx = CathedralPlan.inArena(x+0.5+(x>0?-2:2), z+0.5);
    if (nz||nx) inner++; else tors.add(x+","+z); }
  System.out.println("Torzellen in Arena "+in+", ausserhalb "+out+", Innenseite in Arena "+inner+", ohne: "+tors);
  for (double[] s : new double[][]{{0,10},{0,39.5},{17,40},{-40,-14},{0,-50},{0,-70},{0,44},{0,50}}) System.out.println(Arrays.toString(s)+" "+CathedralPlan.inArena(s[0],s[1]));
}}
