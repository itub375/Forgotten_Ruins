package de.patrick.forgottenruins.gate;
import org.bukkit.*; import java.io.*;
/** Vorschau 0.37: Hoellentor in einer kuenstlichen Nether-Hoehle bauen lassen (echte Lagewahl, Freiraum, Felsstiel). */
public class HellCaveHarness { public static void main(String[] a) throws Exception {
  World w=new World(); long seed=Long.parseLong(a[1]); boolean klein=a.length>2&&a[2].equals("klein");
  java.util.Random rnd=new java.util.Random(seed); double p1=rnd.nextDouble()*9, p2=rnd.nextDouble()*9;
  BlockDataCache c=new BlockDataCache();
  int X=48, Z1=-62, Z2=26;
  for(int x=-X;x<=X;x++) for(int z=Z1;z<=Z2;z++){
    // Hoehlenboden und -decke wellig; "klein": niedrige Hoehle
    int floor=(klein?48:36)+(int)(6*Math.sin(x/11.0+p1)+5*Math.cos(z/9.0+p2));
    int ceil=(klein?96:116)+(int)(4*Math.sin(x/7.0+p2)+4*Math.cos(z/13.0));
    for(int y=0;y<=127;y++){
      Material m;
      if(y<=4||y>=123) m=Material.BEDROCK;
      else if(y<=31 && y>floor) m=Material.LAVA;
      else if(y<=floor || y>=ceil) m=Material.NETHERRACK;
      else m=Material.AIR;
      if(m!=Material.AIR) w.put(x,y,z,c.of(m));
    }
    if(Math.floorMod(x*7+z*3,41)==0) for(int y=110;y<=115;y++) w.put(x,y,z,c.of(Material.LAVA));   // Lava in der Decke
  }
  java.util.Map<Long,String> before=new java.util.HashMap<>();
  for(var e: w.blocks.entrySet()){ long k=e.getKey(); int y=(int)(k&0xFFF); if(y>=2048) y-=4096; if(y>121||e.getValue().getMaterial()==Material.BEDROCK) before.put(k,e.getValue().getAsString()); }
  GateBuilder.Built b=HellIsland.place(w,0,0,0);
  int changed=0; for(var e: before.entrySet()){ var now=w.blocks.get(e.getKey()); if(now==null||!now.getAsString().equals(e.getValue())) changed++; }
  int lavaOnPlaza=0; for(int x=-16;x<=16;x++) for(int z=-30;z<=0;z++) for(int y=b.f();y<=b.f()+3;y++) if(w.data(x,y,z).getMaterial()==Material.LAVA) lavaOnPlaza++;
  System.out.println("F="+b.f()+" Grundgestein/ueber y121 veraendert: "+changed+" Lava auf dem Platz: "+lavaOnPlaza);
  try(PrintWriter p=new PrintWriter(new FileWriter(a[0]))){
    p.println("F "+b.f());
    for(var e: w.blocks.entrySet()){ long k=e.getKey(); int x=(int)(k>>38); if(x>=1<<25) x-=1<<26; int z=(int)((k>>12)&0x3FFFFFF); if(z>=1<<25) z-=1<<26; int y=(int)(k&0xFFF); if(y>=2048) y-=4096;
      p.println(x+" "+y+" "+z+" "+e.getValue().getAsString().replace("minecraft:","")); }
    for(var e: w.signs.entrySet()) p.println("SIGN "+e.getKey()+" "+e.getValue());
  }
 }
 static final class BlockDataCache { java.util.Map<Material,org.bukkit.block.data.BlockData> m=new java.util.HashMap<>(); org.bukkit.block.data.BlockData of(Material x){ return m.computeIfAbsent(x,Bukkit::createBlockData);} }
}
