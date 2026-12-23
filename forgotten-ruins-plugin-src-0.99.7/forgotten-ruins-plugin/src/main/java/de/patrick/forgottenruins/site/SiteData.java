package de.patrick.forgottenruins.site;

import java.util.ArrayList;
import java.util.List;

/** Gespeicherter Zustand eines Ortes (Kirche oder Altar). Wird als JSON in plugins/ForgottenRuins/sites.json abgelegt. */
public final class SiteData {

    public enum State { IDLE, COUNTDOWN, HUNTING }

    public static final class SocketData {
        /** UUID der Statue, die zu diesem Sockel gehoert (auf dem Sockel oder auf der Jagd), sonst null. */
        public String statue;
        /** Ziel der Statue waehrend der Jagd, sonst null. */
        public String target;
        /** Getoetet: erst ab dieser Weltzeit (fullTime) erscheint eine neue. 0 = sofort. */
        public long respawnAt;
    }

    public String id;
    public String type;
    public String world;
    /** GR3 (0.20): Welt des Ortes, "overworld" oder "nether" (siehe {@link Realm}). Fehlt bei alten Orten. */
    public String realm;
    public int ox, oy, oz, rot;
    /** 0.41 (NE8): haengt kopfueber an einer Hoehlendecke (Nether-Kirche); Bauplan-y 0 liegt dann oben. */
    public boolean flip;
    public boolean drained;
    /** Gelaende angepasst (Erdsockel, Hang abgetragen, trockengelegt). */
    public boolean terrainDone;
    public long lastRefill;
    public boolean redeemed;
    /** Altar: welche Figur dort steht (engel/teufel) und welche Variante. */
    public String shrineKind;
    public int shrineVariant;
    /** Bauplan-Variante (Friedhof 0..4, sonst 0). */
    public int variant;
    /** Kirche: Id des angebauten Friedhofs (gesetzt, sobald er steht). */
    public String annex;
    public State state = State.IDLE;
    public int countdown;
    public List<String> participants = new ArrayList<>();
    public List<SocketData> sockets = new ArrayList<>();
    public long lastBellDay = -1;
    /** Kirche: so viele Wurftraenke des Zerfalls lagen seit dem letzten Nachfuellen schon in den Truhen. */
    public int decayPotions;
    /** Goldene Aepfel / Diamanten je Loot-Tabelle (Ebene) seit dem letzten Nachfuellen, fuer die Obergrenzen. */
    public java.util.Map<String, Integer> lootApples = new java.util.HashMap<>();
    public java.util.Map<String, Integer> lootDiamonds = new java.util.HashMap<>();
    /** Schutz Gabriels / Beelzebubs Fliegen: fuer diesen Durchgang schon gewuerfelt (hoechstens ein Buch pro Ort). */
    public boolean holyBookRolled;
    /** KL3: Kartenkette fuer diesen Durchgang schon gewuerfelt (50 % je Ort, nicht je Truhe). */
    public boolean chainMapRolled;
    /** CO2 (0.44): so viele Codex-Seiten lagen seit dem letzten Nachfuellen schon in den Truhen dieses Ortes. */
    public int codexPages;
    /** 0.99.6: so viele Beutetruhen wurden seit dem letzten Nachfuellen schon geoeffnet (fuer die Mindestzahl an Seiten). */
    public int lootChests;
    /** 0.99.6: so viele Seiten sollen es in diesem Durchgang werden (0 = noch nicht gewuerfelt). */
    public int pageTarget;
    /** KO6 (0.44): Kloster, Pulte im Scriptorium seit dem letzten Nachfuellen mit Seiten belegt. */
    public boolean scriptoriumStocked;
    /** L1: so viele Karten lagen schon in den Truhen dieses Ortes (egal welche, bis zum naechsten Nachfuellen). */
    public int maps;
    /** Stand des Bauplans (Friedhof: 0 = Phase 5, 1 = groesserer Friedhof ab 0.9.1). */
    public int layoutVersion;
    /** S5: Seiteneingang vom Friedhof in die Kirche ist durchgebrochen. */
    public boolean sideDoor;
    /** S6: Statuenplaetze als kleine Altaere geschmueckt. */
    public boolean altarDone;
    /** 0.12.0-f: Baeume an Statuen und in der Kirche einmal aufgeraeumt (auch bei aelteren Orten). */
    public boolean treesCleared;
    /** 0.12.0-f: Kirchen-Altaere (falls gesetzt) zurueckgebaut. */
    public boolean churchAltarsRemoved;
    /** Kirche: Plaetze der kleinen Statuen (target bleibt hier leer, das haelt die Statue selbst). */
    public List<SocketData> smalls = new ArrayList<>();

    /** KO3: Truhe in einer Sackgasse des Labyrinths (Bauplan-Koordinaten, Blickrichtung, Beute). */
    public static final class ChestData {
        public int x, y, z, fx, fz;
        public String loot;
    }

    /** Kloster: Startwert des Labyrinths (0 = noch nicht gebaut). */
    public long mazeSeed;
    /** 0.26 (MB1): Michael besiegt (erscheint nie wieder). */
    public boolean michaelDefeated;
    /** GE3 (0.47): Wandgemaelde hinter dem Mini-Boss aufgehaengt (Himmelstor bzw. Hoellentor). */
    public boolean bossPainting;
    /** 0.48: zusaetzliche Baeume auf dem Klostergelaende gepflanzt (Verwilderung, nicht im Innenhof). */
    public boolean groundTrees;
    /** 0.48.1: Schneeschicht im kalten Biom gelegt (oder nicht noetig). */
    public boolean snowDone;
    /** 0.26: Fallgitter der Bosshalle gerade geschlossen (nach einem Absturz beim Start wieder oeffnen). */
    public boolean gateClosed;
    /** Kloster: Anteil der Rundwege beim Bau (fuer /fr site maze, falls sich der Wert in balance.yml spaeter aendert). */
    public double mazeLoops = -1;
    /** Kloster: Truhen in den Sackgassen (vom Labyrinth-Generator gesetzt, werden wie die anderen nachgefuellt). */
    public List<ChestData> mazeChests = new ArrayList<>();
}
