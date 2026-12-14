package de.patrick.forgottenruins.site;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;

/** Die Orte aus dem Datapack. Erkannt werden sie am Herz und am ersten Sockel. */
public enum SiteType {
    /** 0.31 (NE2): auch im Nether, eigenes Raster {@code nether_chapel}, dort ohne Friedhof. */
    CHURCH("forgotten_ruins:ruined_chapel", "forgotten_ruins:nether_chapel", "layouts/church.json", Material.CHISELED_POLISHED_BLACKSTONE, 1),
    /** 0.30 (NE2): auch im Nether, eigenes Raster {@code nether_shrine}. */
    SHRINE("forgotten_ruins:forgotten_shrine", "forgotten_ruins:nether_shrine", "layouts/shrine.json", Material.CHISELED_TUFF, 1),
    /**
     * Phase 5: fuenf Varianten, Datei layouts/graveyard_<v>.json. Herz und Sockel liegen in allen gleich.
     * 0.48: Variante 5 ist der Obstgarten ({@link #ORCHARD_VARIANT}), nur neben Kirchen statt des Friedhofs.
     */
    GRAVEYARD("forgotten_ruins:forgotten_graveyard", null, "layouts/graveyard_%d.json", Material.CHISELED_DEEPSLATE, 6),
    /** Roadmap Phase 3 (KO1–KO5): Klosterruine mit Labyrinth-Keller. 0.33 (NE3): auch im Nether, Raster {@code nether_monastery}. */
    MONASTERY("forgotten_ruins:forgotten_monastery", "forgotten_ruins:nether_monastery", "layouts/monastery.json", Material.CHISELED_TUFF_BRICKS, 1);

    /** Friedhof: Markerblock neben dem Herz verraet die Variante. */
    public static final Material[] GRAVEYARD_MARKERS = {Material.STONE, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF,
            Material.PACKED_MUD};

    /** 0.48: Friedhof-Variante 5 = verwahrloster Obstgarten (Huette, Obstbaeume, kleine Statuen, keine mittlere Statue). */
    public static final int ORCHARD_VARIANT = 5;
    /** 0.55 (Paket 1H): Variante 1 des Klosters = Nether-Festung (eigene Vorlage forgotten_fortress, layouts/fortress.json). */
    public static final int FORTRESS_VARIANT = 1;

    /** 0.48: Zahl der echten Friedhof-Varianten (0..4); eigenstaendige Friedhoefe wuerfeln nur unter diesen. */
    public static final int GRAVE_VARIANTS = 5;

    /**
     * 0.48: Variante des Anbaus an einer Kirche: mit {@code sites.church.orchard-chance} (balance.yml, Standard 0,5) der
     * Obstgarten, sonst einer der fuenf Friedhoefe. {@code roll} liegt in [0, 1), {@code pick} waehlt den Friedhof.
     */
    public static int annexVariant(double roll, int pick) {
        double chance = de.patrick.forgottenruins.BalanceFile.d("sites.church.orchard-chance", 0.5);
        return roll < chance ? ORCHARD_VARIANT : Math.floorMod(pick, GRAVE_VARIANTS);
    }

    public static final Material HEART = Material.REINFORCED_DEEPSLATE;

    public final Key structure;
    /** 0.30 (Phase 5): Struktur im Nether (eigenes Raster und eigene Biome), null = entsteht dort nicht von selbst. */
    public final Key netherStructure;
    public final String layoutFile;
    public final Material socketMarker;
    public final int variants;

    SiteType(String structure, String netherStructure, String layoutFile, Material socketMarker, int variants) {
        this.structure = Key.key(structure);
        this.netherStructure = netherStructure == null ? null : Key.key(netherStructure);
        this.layoutFile = layoutFile;
        this.socketMarker = socketMarker;
        this.variants = variants;
    }

    /** Struktur dieses Typs in der Welt (Nether: eigene, sonst die der Oberwelt). Null, wenn es keine gibt. */
    public Key structureFor(Realm realm) {
        return realm == Realm.NETHER ? this.netherStructure : this.structure;
    }

    /** Ortstyp zu einem Strukturschluessel (Oberwelt oder Nether), sonst null. */
    public static SiteType byKey(Key key) {
        if (key == null) return null;
        for (SiteType t : values()) {
            if (key.equals(t.structure) || key.equals(t.netherStructure)) return t;
        }
        return null;
    }

    /** Ortstyp zu einem Strukturnamen wie in /locate (mit oder ohne forgotten_ruins:), sonst null. */
    public static SiteType byName(String name) {
        String n = name.toLowerCase(java.util.Locale.ROOT);
        for (SiteType t : values()) {
            for (Key k : new Key[] {t.structure, t.netherStructure}) {
                if (k != null && (k.asString().equals(n) || k.value().equals(n))) return t;
            }
        }
        return null;
    }

    /** 0.55: so viele Bauplaene gibt es (Kloster: Kloster und Nether-Festung). */
    public int layoutCount() {
        return this == MONASTERY ? 2 : this.variants;
    }

    public String layoutFile(int variant) {
        if (this == MONASTERY && variant == FORTRESS_VARIANT) return "layouts/fortress.json";   // 0.55
        return this.variants > 1 ? String.format(this.layoutFile, variant) : this.layoutFile;
    }

    /** Ort mit einer einzelnen mittleren Statue, deren Figur beim Anlegen ausgewuerfelt wird (Altar, Friedhof). */
    public boolean randomKind() {
        return this == SHRINE || this == GRAVEYARD;
    }

    /** Name in Befehlen und Kartenschluesseln: church, shrine, graveyard, monastery. */
    public String id() {
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Deutscher Name fuer Meldungen. */
    public String displayName() {
        return switch (this) {
            case CHURCH -> "Kirche";
            case GRAVEYARD -> "Friedhof";               // Obstgarten: Site.displayName()
            case SHRINE -> "Altar";
            case MONASTERY -> "Kloster";
        };
    }
}
