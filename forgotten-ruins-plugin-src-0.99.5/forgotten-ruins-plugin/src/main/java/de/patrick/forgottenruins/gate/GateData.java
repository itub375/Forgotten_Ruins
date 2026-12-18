package de.patrick.forgottenruins.gate;

import java.util.ArrayList;
import java.util.List;

/** Gespeicherter Zustand eines Tors (Himmelstor bzw. Hoellentor). Liegt in plugins/ForgottenRuins/gates.json. */
public final class GateData {
    /** heaven / hell */
    public String kind;
    /** Welt des Tors (Himmelstor: Hauptwelt, Hoellentor seit 0.37: Nether) und Torstelle (Suedrand des Platzes). */
    public String world;
    public int x, z;
    /** TO1 (0.28): Lage festgelegt? Ein Tor bekommt seine Lage erst mit der ersten Karte. */
    public boolean placed;
    /** Hoehe, auf der man auf dem Platz steht (gesetzt beim Bau). */
    public int y;
    public boolean built;
    /** Stand des Bauplans, mit dem der Tempel gebaut wurde ({@link GateBuilder#LAYOUT_VERSION}). */
    public int layout;
    /** Rauchpunkt ueber dem Portal (Hoellentor). */
    public int sx, sy, sz;
    /** Variante der Statue je Sockel, -1 = leer. 7 Sockel (TO2): 0–5 im Halbkreis fuer v0–v5, 6 mittig fuer den Mini-Boss
     * (Himmelstor seit 0.28, Hoellentor seit 0.37). */
    public int[] slots = {-1, -1, -1};
    /** UUID des Interaction-Wesens der Statue je Sockel. */
    public String[] statues = new String[3];
    public boolean open;
    /** Boss besiegt: Portal bleibt fuer immer offen, die Statuen bleiben stehen (Teil 6.4). */
    public boolean conquered;
    /** Rueckkehrportal in der Dimension: gebaut, und wo (Mitte unten, Rahmenebene). */
    public boolean returnBuilt;
    public int rx, ry, rz;
    /** Stand des Bauplans des Rueckkehrportals. */
    public int returnLayout;
    /** Statuen, die zerfallen sollen, sobald ihr Chunk geladen ist. */
    public List<String> pendingCrumble = new ArrayList<>();
    /** UID der Hauptwelt beim Bau des Tempels bzw. der Dimension beim Bau des Rueckkehrportals. Passt sie nicht mehr
     * (Welt neu erzeugt, plugins-Ordner behalten), wird das Tor neu festgelegt und gebaut. */
    public String worldUid;
    public String returnWorldUid;
    /** Beim naechsten Bau (neuer Bauplan) Statuen und offenen Zustand uebernehmen. */
    public boolean keepOnRebuild;
    /** Stand von Altaeren und Himmelstreppe (GateBuilder.DECOR_VERSION). */
    public int decor;

    public int filled() {
        int n = 0;
        for (int s : this.slots) if (s >= 0) n++;
        return n;
    }
}
