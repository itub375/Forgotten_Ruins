package de.patrick.forgottenruins.gate;
import org.bukkit.*; import java.io.*;
/** Vorschau Hoellentor (Phase 5): Insel frei schwebend (a[1] = "frei") oder auf einem Felsstiel ("stiel"). */
public class HellHarness { public static void main(String[] a) throws Exception {
  World w=new World(); int f=90; boolean stiel=a.length>1 && a[1].equals("stiel");
  if(stiel){ int g=48; for(int x=-34;x<=34;x++) for(int z=-50;z<=22;z++){ int gy=g+(int)(2*Math.sin(x/7.0)+1.5*Math.cos(z/6.0));
      for(int y=gy-3;y<=gy;y++) w.put(x,y,z,Bukkit.createBlockData(Material.NETHERRACK)); }
    HellIsland.anchor(w,0,0,f,g-1); }
  HellIsland.build(w,0,0,f);
  try(PrintWriter p=new PrintWriter(new FileWriter(a[0]))){
    p.println("F "+f);
    for(var e: w.blocks.entrySet()){ long k=e.getKey(); int x=(int)(k>>38); if(x>=1<<25) x-=1<<26; int z=(int)((k>>12)&0x3FFFFFF); if(z>=1<<25) z-=1<<26; int y=(int)(k&0xFFF); if(y>=2048) y-=4096;
      p.println(x+" "+y+" "+z+" "+e.getValue().getAsString().replace("minecraft:","")); }
    for(var e: w.signs.entrySet()) p.println("SIGN "+e.getKey()+" "+e.getValue());
  }
  System.out.println("Bloecke: "+w.blocks.size());
 }}
