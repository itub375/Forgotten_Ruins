package net.kyori.adventure.text;
public final class Component { public final String t; Component(String t){this.t=t;} public static Component empty(){return new Component("");} public static Component text(String s){return new Component(s);} }
