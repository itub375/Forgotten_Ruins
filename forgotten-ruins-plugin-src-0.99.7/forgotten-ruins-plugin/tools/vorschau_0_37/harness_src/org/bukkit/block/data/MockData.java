package org.bukkit.block.data;
import org.bukkit.Material;
public class MockData implements BlockData, Rotatable, Lightable {
  public final Material m; public String props;
  MockData(Material m, String p){this.m=m;this.props=p;}
  public static BlockData of(Material m, String p){ return m.name().endsWith("_LEAVES") ? new Leaves0(m,p) : new MockData(m,p); }
  public Material getMaterial(){return m;}
  public String getAsString(){return "minecraft:"+m.name().toLowerCase()+props;}
  public void setRotation(org.bukkit.block.BlockFace f){ props="[rotation="+f+"]"; }
  public boolean isLit(){ return props.contains("lit=true"); }
  public void setLit(boolean b){ props=props.replace("lit=true","lit=X").replace("lit=false","lit=X").replace("lit=X","lit="+b); }
  static class Leaves0 extends MockData implements org.bukkit.block.data.type.Leaves { Leaves0(Material m,String p){super(m,p);} public boolean isPersistent(){return false;} }
}
