package de.patrick.forgottenruins.gate;
import org.bukkit.*; import de.patrick.forgottenruins.dimension.DimensionKind; import java.io.*;
public class Harness { public static void main(String[] a) throws Exception {
  World w=new World();
  // Wald: wellige Wiese, ein paar Baeume
  for(int x=-40;x<=40;x++) for(int z=-60;z<=120;z++){ int gy=64+(int)(2*Math.sin(x/9.0)+1.5*Math.cos(z/11.0));
    for(int y=gy-3;y<=gy;y++) w.put(x,y,z,Bukkit.createBlockData(y==gy?Material.GRASS_BLOCK:Material.DIRT));
    double h=GateBuilder_hash(x,z);
    if(h<0.02 && Math.abs(x)>3){ for(int y=gy+1;y<gy+7;y++) w.put(x,y,z,Bukkit.createBlockData(Material.OAK_LOG));
      for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++) for(int y=gy+5;y<gy+9;y++) if(Math.abs(dx)+Math.abs(dz)+Math.max(0,y-gy-7)<4 && w.data(x+dx,y,z+dz).getMaterial().isAir()) w.put(x+dx,y,z+dz,Bukkit.createBlockData(Material.OAK_LEAVES)); } }
  GateBuilder.Built b=GateBuilder.buildTemple(w, DimensionKind.HEAVEN, 0, 0, 0);
  // Sockel nach Statue: alle 7 Schalen an, falls Argument "lit"
  try(PrintWriter p=new PrintWriter(new FileWriter(a[0]))){
    p.println("F "+b.f());
    for(var e: w.blocks.entrySet()){ long k=e.getKey(); int x=(int)(k>>38); if(x>=1<<25) x-=1<<26; int z=(int)((k>>12)&0x3FFFFFF); if(z>=1<<25) z-=1<<26; int y=(int)(k&0xFFF); if(y>=2048) y-=4096;
      p.println(x+" "+y+" "+z+" "+e.getValue().getAsString().replace("minecraft:","")); }
    for(var e: w.signs.entrySet()) p.println("SIGN "+e.getKey()+" "+e.getValue());
  }
  System.out.println("F="+b.f());
 }
 static double GateBuilder_hash(int x,int z){ long h=x*0x632BE59BD9B4E019L ^ z*0x8CB92BA72F3D8DD7L ^ 5*0xBF58476D1CE4E5B9L; h^=h>>>33; h*=0xFF51AFD7ED558CCDL; h^=h>>>33; return (h>>>11)*0x1.0p-53; }
}
