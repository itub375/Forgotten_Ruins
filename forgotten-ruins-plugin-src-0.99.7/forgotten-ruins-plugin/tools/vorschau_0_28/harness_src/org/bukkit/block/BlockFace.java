package org.bukkit.block;
public enum BlockFace { NORTH(0,-1), SOUTH(0,1), EAST(1,0), WEST(-1,0), UP(0,0), DOWN(0,0);
 final int x,z; BlockFace(int x,int z){this.x=x;this.z=z;} public int getModX(){return x;} public int getModZ(){return z;} }
