package de.patrick.forgottenruins.statue;
public final class Figures { public static final int MAX_VARIANTS=6, MINI_BOSS=10;
 public static String name(StatueKind k,int v){
  String[] a=k==StatueKind.ENGEL?new String[]{"Uriel","Azrael","Jophiel","Raphael","Gabriel","Camael"}:new String[]{"Asmoday","Aym","Amon","Focalor","Morax","Malphas"};
  return v==MINI_BOSS?(k==StatueKind.ENGEL?"Michael":"Behemoth"):a[v]; } }
