package org.bukkit;
import org.bukkit.block.data.*;
public final class Bukkit {
  public static BlockData createBlockData(Material m){ return MockData.of(m, ""); }
  public static BlockData createBlockData(String s){
    String n=s.replace("minecraft:",""); String props=""; int i=n.indexOf('[');
    if(i>=0){ props=n.substring(i); n=n.substring(0,i);} Material m=Material.matchMaterial(n);
    if(m==null) throw new IllegalArgumentException(s); return MockData.of(m, props); }
}
