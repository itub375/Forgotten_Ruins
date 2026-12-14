package de.patrick.forgottenruins.statue;
public final class Figures { public static final int MAX_VARIANTS=6, MINI_BOSS=10;
 public static String name(StatueKind k,int v){ String[] a={"Uriel","Azrael","Jophiel","Raphael","Gabriel","Camael"}; return v==MINI_BOSS?"Michael":a[v]; } }
