package org.bukkit;
import org.bukkit.block.*; import org.bukkit.block.data.*; import java.util.*;
public class World {
  public final Map<Long,BlockData> blocks=new HashMap<>(); public final Map<String,String> signs=new HashMap<>();
  static long k(int x,int y,int z){ return ((long)(x&0x3FFFFFF)<<38)|((long)(z&0x3FFFFFF)<<12)|(y&0xFFF); }
  static final BlockData AIR=Bukkit.createBlockData(Material.AIR);
  public BlockData data(int x,int y,int z){ return blocks.getOrDefault(k(x,y,z), AIR); }
  public void put(int x,int y,int z,BlockData d){ if(d.getMaterial().isAir()) blocks.remove(k(x,y,z)); else blocks.put(k(x,y,z),d); }
  public Block getBlockAt(int x,int y,int z){ return new Block(this,x,y,z); }
  public int getMinHeight(){return -64;} public int getMaxHeight(){return 320;}
  public int getHighestBlockYAt(int x,int z){ return getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING); }
  public int getHighestBlockYAt(int x,int z,HeightMap h){
    for(int y=319;y>=-64;y--){ Material m=data(x,y,z).getMaterial(); if(m.isAir()) continue;
      if(h==HeightMap.MOTION_BLOCKING_NO_LEAVES && m.name().endsWith("_LEAVES")) continue;
      if((h==HeightMap.MOTION_BLOCKING||h==HeightMap.MOTION_BLOCKING_NO_LEAVES) && !m.isSolid() && m!=Material.WATER) continue;
      if(h==HeightMap.OCEAN_FLOOR && !m.isSolid()) continue;
      return y; } return -64; }
}
