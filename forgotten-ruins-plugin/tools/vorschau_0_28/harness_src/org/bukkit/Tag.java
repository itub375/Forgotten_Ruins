package org.bukkit;
public final class Tag { final String suf; Tag(String s){suf=s;}
 public static final Tag LOGS=new Tag("_LOG"), LEAVES=new Tag("_LEAVES");
 public boolean isTagged(Material m){ return m.name().endsWith(suf); } }
