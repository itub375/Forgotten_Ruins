package org.bukkit.block;
import org.bukkit.*; import org.bukkit.block.data.*;
public final class Block {
  final World w; final int x,y,z; public Block(World w,int x,int y,int z){this.w=w;this.x=x;this.y=y;this.z=z;}
  public Material getType(){ return w.data(x,y,z).getMaterial(); }
  public BlockData getBlockData(){ return w.data(x,y,z); }
  public void setType(Material m, boolean p){ w.put(x,y,z, Bukkit.createBlockData(m)); }
  public void setType(Material m){ setType(m,true); }
  public void setBlockData(BlockData d, boolean p){ w.put(x,y,z,d); }
  public boolean isPassable(){ return !getType().isSolid(); }
  public boolean isLiquid(){ return getType()==Material.WATER||getType()==Material.LAVA; }
  public boolean isEmpty(){ return getType().isAir(); }
  public Block getRelative(int dx,int dy,int dz){ return w.getBlockAt(x+dx,y+dy,z+dz); }
  public Block getRelative(BlockFace f){ return w.getBlockAt(x+f.getModX(),y,z+f.getModZ()); }
  public int getX(){return x;} public int getY(){return y;} public int getZ(){return z;}
  public World getWorld(){return w;}
  public BlockState getState(){
    if(!getType().name().contains("SIGN")) return (a,b)->true;
    final StringBuilder txt=new StringBuilder();
    return new Sign(){ public org.bukkit.block.sign.SignSide getSide(org.bukkit.block.sign.Side s){ return new org.bukkit.block.sign.SignSide(){
        public void line(int i, net.kyori.adventure.text.Component c){ if(!c.t.isEmpty()) txt.append(c.t).append('|'); }
        public void setColor(DyeColor c){} public void setGlowingText(boolean b){} }; }
      public void setWaxed(boolean b){} public boolean update(boolean a,boolean b){ w.signs.put(x+" "+y+" "+z, txt.toString()); return true; } };
  }
}
